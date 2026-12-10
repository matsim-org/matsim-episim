package org.matsim.episim.run.scenarios;

import org.matsim.episim.model.VirusStrain;
import org.matsim.episim.run.scenarios.MultiSeasonImport.Season;
import org.matsim.episim.run.scenarios.MultiSeasonStrains.Lineage;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The horizon of a multi-season run: its last day and the lineage of each season after 2025/26.
 *
 * <p>The seasons 2022/23 to 2025/26 ({@link MultiSeasonImport#SEASONS}) have data: notifications, sentinel subtypes,
 * vaccination coverage. A horizon beyond {@link MultiSeasonImport#HORIZON_END} adds a season for every year whose window
 * (Monday of KW39 to Sunday of KW20, {@link MultiSeasonImport#window(int)}) starts on or before the last day, its window cut at
 * the last day. Such a season has one new strain ({@link MultiSeasonStrains#future}) of the lineage given for it, the mean
 * daily import of the seasons with data ({@link MultiSeasonImport#importSchedules}), no vaccination, the school holidays of
 * the last complete school year repeated ({@link MultiSeasonPolicy}) and the average weather year where there is no weather
 * ({@link InfluenzaParameterisation#weatherOutdoorFraction(String, String, LocalDate, LocalDate)}).</p>
 *
 * @param end            last day of the run, from {@link MultiSeasonImport#HORIZON_END} to {@link #MAX_END}
 * @param futureLineages the lineage of each season after 2025/26 in order; a season beyond the list takes its last entry,
 *                       and A(H3N2), the lineage of 2025/26, if the list is empty
 */
public record MultiSeasonHorizon(LocalDate end, List<Lineage> futureLineages) {

	/** The latest last day: the end of the window of 2034/35 (declared before {@link #KNOWN}, which the constructor checks against it). */
	public static final LocalDate MAX_END = MultiSeasonImport.window(2034)[1];

	/** The horizon of the four seasons with data. */
	public static final MultiSeasonHorizon KNOWN = new MultiSeasonHorizon(MultiSeasonImport.HORIZON_END, List.of());

	/** The generator arguments of the horizon. */
	public static final String END_ARGUMENT = "--horizon-end";
	public static final String LINEAGES_ARGUMENT = "--future-lineages";

	private static final Pattern END_LINE = Pattern.compile("(?m)^end:[ \\t]*(\\S+)[ \\t]*$");

	public MultiSeasonHorizon {
		if (end == null || end.isBefore(MultiSeasonImport.HORIZON_END) || end.isAfter(MAX_END))
			throw new IllegalArgumentException("The horizon has to end between " + MultiSeasonImport.HORIZON_END + " and " + MAX_END
					+ ": " + end);
		futureLineages = List.copyOf(futureLineages);
	}

	/** The horizon and the other arguments of a generator. */
	public record Arguments(MultiSeasonHorizon horizon, List<String> rest) {
	}

	/**
	 * Takes {@value #END_ARGUMENT} {@code yyyy-mm-dd} and {@value #LINEAGES_ARGUMENT} {@code H3N2,H1N1,...} out of the
	 * arguments; without them the horizon is {@link #KNOWN}.
	 */
	public static Arguments parse(List<String> arguments) {
		LocalDate end = KNOWN.end();
		List<Lineage> lineages = List.of();
		List<String> rest = new ArrayList<>();
		for (int i = 0; i < arguments.size(); i++) {
			String argument = arguments.get(i);
			if (!argument.equals(END_ARGUMENT) && !argument.equals(LINEAGES_ARGUMENT)) {
				rest.add(argument);
				continue;
			}
			if (i + 1 >= arguments.size())
				throw new IllegalArgumentException(argument + " needs a value");
			String value = arguments.get(++i);
			if (argument.equals(END_ARGUMENT))
				end = LocalDate.parse(value.strip());
			else
				lineages = Arrays.stream(value.split(",")).map(String::strip).filter(v -> !v.isEmpty()).map(Lineage::parse).toList();
		}
		return new Arguments(new MultiSeasonHorizon(end, lineages), rest);
	}

	/** First day of the run. */
	public LocalDate start() {
		return MultiSeasonImport.HORIZON_START;
	}

	/** Number of days of the run, the first and the last day included. */
	public int days() {
		return (int) (ChronoUnit.DAYS.between(start(), end) + 1);
	}

	/** The lineage of the {@code index}-th season after 2025/26, counted from 0. */
	public Lineage futureLineage(int index) {
		if (futureLineages.isEmpty())
			return Lineage.H3N2;
		return futureLineages.get(Math.min(index, futureLineages.size() - 1));
	}

	/**
	 * The seasons of the run: {@link MultiSeasonImport#SEASONS}, then one season for every later year whose window starts on or
	 * before {@link #end()}, cut at it.
	 */
	public List<Season> seasons() {
		List<Season> seasons = new ArrayList<>(MultiSeasonImport.SEASONS);
		int year = MultiSeasonImport.SEASONS.get(MultiSeasonImport.SEASONS.size() - 1).start().getYear() + 1;
		for (int index = 0; ; index++, year++) {
			LocalDate[] window = MultiSeasonImport.window(year);
			if (window[0].isAfter(end))
				break;
			VirusStrain strain = MultiSeasonStrains.future(futureLineage(index), year);
			seasons.add(new Season(MultiSeasonImport.seasonName(year), window[0], window[1].isAfter(end) ? end : window[1],
					strain, null, null));
		}
		return seasons;
	}

	/** The strains of the run, see {@link MultiSeasonStrains#all(List)}. */
	public List<InfluenzaParameterisation.StrainSpec> strains() {
		return MultiSeasonStrains.all(seasons());
	}

	/**
	 * Sets {@code end:} of a scenario.yaml ({@link ScenarioDescriptor}) to {@link #end()}, so that the batches run the whole
	 * horizon; leaves the file as it is if it already has that end.
	 */
	public void writeEnd(Path scenarioYaml) throws IOException {
		String text = Files.readString(scenarioYaml, StandardCharsets.UTF_8);
		Matcher matcher = END_LINE.matcher(text);
		if (!matcher.find())
			throw new IllegalArgumentException("No 'end:' line in " + scenarioYaml);
		if (matcher.group(1).equals(end.toString()))
			return;
		Files.writeString(scenarioYaml, text.substring(0, matcher.start(1)) + end + text.substring(matcher.end(1)), StandardCharsets.UTF_8);
	}
}
