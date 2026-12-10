package org.matsim.episim.run.scenarios;

import org.matsim.episim.model.FaceMask;
import org.matsim.episim.policy.FixedPolicy;
import org.matsim.episim.policy.Restriction;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The policy of the multi-season influenza scenario (docs/influenza-multiseasonal.md, sections 1.3 and 6.2; decisions D6, D8;
 * assumption A28): the masks of 2022/23 and the school closures in the school holidays of the whole horizon.
 *
 * <p>Where the holiday file ends before the horizon, the holidays of its last complete school year (one with a summer holiday)
 * are repeated, see {@link #extended(List, LocalDate)}.</p>
 */
public final class MultiSeasonPolicy {

	/** The containers in which masks are worn in 2022/23, as in the COVID Cologne scenario. */
	public static final String[] MASK_CONTAINERS = {"pt", "errands", "shop_daily", "shop_other"};

	/** The containers of the working contacts, whose attendance a variant reduces in the Christmas holidays. */
	public static final String[] WORK_CONTAINERS = {"work", "business"};

	/** Share of cloth masks in {@link #MASK_CONTAINERS}, as in the COVID Cologne scenario. */
	public static final double CLOTH_MASKS = 0.45;

	/** Share of surgical masks in {@link #MASK_CONTAINERS}, as in the COVID Cologne scenario. */
	public static final double SURGICAL_MASKS = 0.45;

	/**
	 * Last day with masks. The NRW requirement in local public transport ended on 1 February 2023 (long-distance transport:
	 * 2 February 2023), so the masks are removed from that day.
	 */
	public static final LocalDate LAST_MASK_DAY = LocalDate.parse("2023-01-31");

	/** A school holiday of Nordrhein-Westfalen, first and last day both included. */
	public record Holiday(String schoolYear, String name, LocalDate first, LocalDate last) {
	}

	/** The holiday that makes a school year complete in the file. */
	static final String SUMMER = "summer";

	/** Holidays tied to Easter: the Easter holidays and the single days around Ascension and Whitsun. */
	static final Set<String> EASTER_BOUND = Set.of("easter", "whit_day", "bridge_day");

	private MultiSeasonPolicy() {
	}

	/**
	 * The policy for the horizon: masks from its first day to {@link #LAST_MASK_DAY}, and the closure of the schools in every
	 * holiday of the file that touches the horizon.
	 */
	public static FixedPolicy.ConfigBuilder build(Path holidaysFile, LocalDate horizonStart, LocalDate horizonEnd) throws IOException {
		return build(holidaysFile, horizonStart, horizonEnd, MultiSeasonVariant.BASE);
	}

	/**
	 * As {@link #build(Path, LocalDate, LocalDate)} with the levers of a variant: the attendance of the schools in the holidays,
	 * and a reduction of the contacts at work in the Christmas holidays.
	 */
	public static FixedPolicy.ConfigBuilder build(Path holidaysFile, LocalDate horizonStart, LocalDate horizonEnd,
												  MultiSeasonVariant variant) throws IOException {

		FixedPolicy.ConfigBuilder policy = FixedPolicy.config();

		masks(policy, horizonStart);
		for (Holiday holiday : extended(readHolidays(holidaysFile), horizonEnd)) {
			if (holiday.last().isBefore(horizonStart) || holiday.first().isAfter(horizonEnd))
				continue;
			InfluenzaParameterisation.closeSchools(policy, holiday.first().toString(), holiday.last().toString(),
					variant.holidaySchoolFraction());
			if (holiday.name().equals("christmas") && variant.christmasWorkFraction() < 1.0) {
				policy.restrict(holiday.first(), variant.christmasWorkFraction(), WORK_CONTAINERS);
				policy.restrict(holiday.last().plusDays(1), 1.0, WORK_CONTAINERS);
			}
		}

		return policy;
	}

	/**
	 * 45 % cloth and 45 % surgical masks in the containers of {@link #MASK_CONTAINERS} from {@code horizonStart}, and none
	 * from the day after {@link #LAST_MASK_DAY}. A restriction with no mask share at all would leave the masks as they are,
	 * so the end is a restriction with both shares set to zero.
	 */
	static void masks(FixedPolicy.ConfigBuilder policy, LocalDate horizonStart) {
		policy.restrict(horizonStart, Restriction.ofMask(Map.of(FaceMask.CLOTH, CLOTH_MASKS, FaceMask.SURGICAL, SURGICAL_MASKS)),
				MASK_CONTAINERS);
		policy.restrict(LAST_MASK_DAY.plusDays(1), Restriction.ofMask(Map.of(FaceMask.CLOTH, 0.0, FaceMask.SURGICAL, 0.0)),
				MASK_CONTAINERS);
	}

	/**
	 * Reads the holiday file: comment lines start with {@code #}; the header names the columns {@code school_year},
	 * {@code holiday}, {@code first_day} and {@code last_day}; the separator is a tab.
	 */
	public static List<Holiday> readHolidays(Path file) throws IOException {
		List<Holiday> holidays = new ArrayList<>();
		String[] header = null;
		for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
			if (line.isBlank() || line.startsWith("#"))
				continue;
			String[] cols = line.split("\t", -1);
			if (header == null) {
				header = cols;
				continue;
			}
			holidays.add(new Holiday(cols[column(header, "school_year")], cols[column(header, "holiday")],
					LocalDate.parse(cols[column(header, "first_day")]), LocalDate.parse(cols[column(header, "last_day")])));
		}
		if (header == null)
			throw new IllegalArgumentException("No header in " + file);

		// the closure ends the day after the holiday; two holidays that touch would put two values on one day
		for (int i = 1; i < holidays.size(); i++)
			if (!holidays.get(i).first().isAfter(holidays.get(i - 1).last().plusDays(1)))
				throw new IllegalArgumentException("The holidays " + holidays.get(i - 1) + " and " + holidays.get(i) + " touch or overlap");

		return holidays;
	}

	/**
	 * The holidays and, for every school year after the last complete one of the list (a school year with a {@value #SUMMER}
	 * holiday) up to the school year of {@code horizonEnd}, each holiday of that last complete year whose name the school year
	 * lacks, moved by whole years: the Easter-bound ones ({@link #EASTER_BOUND}) by the shift of Easter Sunday, the others to the
	 * same weekday nearest the same date. A moved holiday that would touch or overlap another one is left out. Sorted by the
	 * first day.
	 */
	public static List<Holiday> extended(List<Holiday> holidays, LocalDate horizonEnd) {

		int template = -1;
		for (Holiday holiday : holidays)
			if (holiday.name().equals(SUMMER))
				template = Math.max(template, startYear(holiday.schoolYear()));
		List<Holiday> result = new ArrayList<>(holidays);
		if (template < 0)
			return result;

		int last = template;
		for (Holiday holiday : holidays)
			last = Math.max(last, startYear(holiday.schoolYear()));
		int lastNeeded = Math.max(last, horizonEnd.getMonthValue() >= 8 ? horizonEnd.getYear() : horizonEnd.getYear() - 1);

		final int t = template;
		List<Holiday> pattern = holidays.stream().filter(h -> startYear(h.schoolYear()) == t).toList();
		for (int year = template + 1; year <= lastNeeded; year++) {
			String schoolYear = MultiSeasonImport.seasonName(year);
			Set<String> present = new HashSet<>();
			for (Holiday holiday : holidays)
				if (holiday.schoolYear().equals(schoolYear))
					present.add(holiday.name());
			for (Holiday holiday : pattern) {
				if (present.contains(holiday.name()))
					continue;
				Holiday moved = moved(holiday, year - template, schoolYear);
				if (result.stream().noneMatch(other -> touches(moved, other)))
					result.add(moved);
			}
		}
		result.sort(Comparator.comparing(Holiday::first));
		return result;
	}

	/** The holiday moved by {@code years} whole years, see {@link #extended(List, LocalDate)}. */
	static Holiday moved(Holiday holiday, int years, String schoolYear) {
		long length = ChronoUnit.DAYS.between(holiday.first(), holiday.last());
		LocalDate first;
		if (EASTER_BOUND.contains(holiday.name())) {
			int year = holiday.first().getYear();
			first = holiday.first().plusDays(ChronoUnit.DAYS.between(easterSunday(year), easterSunday(year + years)));
		} else {
			first = holiday.first().plusYears(years);
			int delta = holiday.first().getDayOfWeek().getValue() - first.getDayOfWeek().getValue();
			if (delta > 3)
				delta -= 7;
			if (delta < -3)
				delta += 7;
			first = first.plusDays(delta);
		}
		return new Holiday(schoolYear, holiday.name(), first, first.plusDays(length));
	}

	/** Easter Sunday of the Gregorian calendar (anonymous Gregorian algorithm). */
	static LocalDate easterSunday(int year) {
		int a = year % 19, b = year / 100, c = year % 100, d = b / 4, e = b % 4, f = (b + 8) / 25, g = (b - f + 1) / 3;
		int h = (19 * a + b - d - g + 15) % 30, i = c / 4, k = c % 4, l = (32 + 2 * e + 2 * i - h - k) % 7;
		int m = (a + 11 * h + 22 * l) / 451;
		int month = (h + l - 7 * m + 114) / 31, day = (h + l - 7 * m + 114) % 31 + 1;
		return LocalDate.of(year, month, day);
	}

	/** Whether two holidays overlap or touch (the closure ends on the day after a holiday). */
	private static boolean touches(Holiday a, Holiday b) {
		return !a.first().isAfter(b.last().plusDays(1)) && !b.first().isAfter(a.last().plusDays(1));
	}

	private static int startYear(String schoolYear) {
		return Integer.parseInt(schoolYear.substring(0, 4));
	}

	private static int column(String[] header, String name) {
		for (int i = 0; i < header.length; i++)
			if (header[i].equals(name))
				return i;
		throw new IllegalArgumentException("Column '" + name + "' missing in the holiday file");
	}
}
