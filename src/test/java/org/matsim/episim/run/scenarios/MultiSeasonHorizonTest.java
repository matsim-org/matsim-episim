package org.matsim.episim.run.scenarios;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.matsim.episim.EpisimPerson.DiseaseStatus;
import org.matsim.episim.model.VirusStrain;
import org.matsim.episim.run.scenarios.MultiSeasonImport.Season;
import org.matsim.episim.run.scenarios.MultiSeasonPolicy.Holiday;
import org.matsim.episim.run.scenarios.MultiSeasonStrains.Lineage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class MultiSeasonHorizonTest {

	@TempDir
	Path folder;

	/** The rule of the windows gives the four seasons with data. */
	@Test
	void windowRuleGivesTheKnownSeasons() {
		for (Season season : MultiSeasonImport.SEASONS) {
			int year = season.start().getYear();
			assertThat(MultiSeasonImport.window(year)).containsExactly(season.start(), season.end());
			assertThat(MultiSeasonImport.seasonName(year)).isEqualTo(season.name());
		}
		assertThat(MultiSeasonImport.window(2026)).containsExactly(LocalDate.parse("2026-09-21"), LocalDate.parse("2027-05-23"));
	}

	@Test
	void knownHorizonHasTheFourSeasons() {
		assertThat(MultiSeasonHorizon.KNOWN.seasons()).isEqualTo(MultiSeasonImport.SEASONS);
		assertThat(MultiSeasonHorizon.KNOWN.strains()).isEqualTo(MultiSeasonStrains.all());
		assertThat(MultiSeasonHorizon.KNOWN.days()).isEqualTo(1330);
		assertThat(MultiSeasonImmunity.CURVE_DAYS).containsExactly(0, 365, 730, 1095, 1460);
	}

	@Test
	void futureSeasonsFollowTheLineagesAndAreCutAtTheEnd() {
		MultiSeasonHorizon horizon = new MultiSeasonHorizon(LocalDate.parse("2028-01-31"), List.of(Lineage.H1N1PDM09));
		List<Season> future = horizon.seasons().subList(4, horizon.seasons().size());

		assertThat(future).extracting(Season::name).containsExactly("2026/27", "2027/28");
		// a season beyond the list takes its last lineage
		assertThat(future).extracting(s -> s.main().getVirusStrainName()).containsExactly("H1N1pdm09_2026_27", "H1N1pdm09_2027_28");
		assertThat(future.get(1).end()).isEqualTo(LocalDate.parse("2028-01-31"));
		assertThat(horizon.strains()).hasSize(7);

		// without lineages A(H3N2); a season whose window starts after the end is left out
		MultiSeasonHorizon summer = new MultiSeasonHorizon(LocalDate.parse("2026-08-01"), List.of());
		assertThat(summer.seasons()).isEqualTo(MultiSeasonImport.SEASONS);
		assertThat(new MultiSeasonHorizon(LocalDate.parse("2026-09-21"), List.of()).seasons().get(4).main().getVirusStrainName())
				.isEqualTo("H3N2_2026_27");
	}

	@Test
	void parsesTheArguments() {
		MultiSeasonHorizon.Arguments parsed = MultiSeasonHorizon.parse(List.of("cologne-multiseason", "--horizon-end", "2027-05-23",
				"--future-lineages", "h3n2, H1N1,BVic", "--without-vaccination"));
		assertThat(parsed.rest()).containsExactly("cologne-multiseason", "--without-vaccination");
		assertThat(parsed.horizon().end()).isEqualTo(LocalDate.parse("2027-05-23"));
		assertThat(parsed.horizon().futureLineages()).containsExactly(Lineage.H3N2, Lineage.H1N1PDM09, Lineage.BVIC);

		assertThat(MultiSeasonHorizon.parse(List.of("berlin-multiseason")).horizon()).isEqualTo(MultiSeasonHorizon.KNOWN);
		assertThatThrownBy(() -> MultiSeasonHorizon.parse(List.of("--horizon-end", "2026-01-01")))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> MultiSeasonHorizon.parse(List.of("--future-lineages", "H5N1")))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> MultiSeasonHorizon.parse(List.of("--horizon-end"))).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void lineageComesFromTheName() {
		assertThat(MultiSeasonStrains.lineage(MultiSeasonStrains.H3N2K_2025_26)).isEqualTo(Lineage.H3N2);
		assertThat(MultiSeasonStrains.lineage(MultiSeasonStrains.H1N1PDM09_2023_24)).isEqualTo(Lineage.H1N1PDM09);
		assertThat(MultiSeasonStrains.lineage(MultiSeasonStrains.BVIC)).isEqualTo(Lineage.BVIC);
		assertThat(MultiSeasonStrains.future(Lineage.BVIC, 2029).getVirusStrainName()).isEqualTo("BVic_2029_30");
	}

	/** Within a lineage r is the product of the steps; the pairs of the seasons with data keep their values. */
	@Test
	void relationIsTheProductOfTheSteps() {
		MultiSeasonImmunity.Parameters p = MultiSeasonImmunity.Parameters.defaults().withH1n1Pair(0.5).withFutureDrift(0.3);
		MultiSeasonHorizon horizon = new MultiSeasonHorizon(LocalDate.parse("2028-05-21"), List.of(Lineage.H3N2, Lineage.H1N1PDM09));
		List<VirusStrain> order = horizon.strains().stream().map(InfluenzaParameterisation.StrainSpec::strain).toList();
		VirusStrain h3n2Future = MultiSeasonStrains.future(Lineage.H3N2, 2026);
		VirusStrain h1n1Future = MultiSeasonStrains.future(Lineage.H1N1PDM09, 2027);
		DiseaseStatus infection = DiseaseStatus.infectedButNotContagious;

		assertThat(MultiSeasonImmunity.relation(MultiSeasonStrains.H3N2_2022_23, MultiSeasonStrains.H3N2K_2025_26, infection, p, order))
				.isEqualTo(0.4);
		assertThat(MultiSeasonImmunity.relation(MultiSeasonStrains.H3N2K_2025_26, h3n2Future, infection, p, order)).isEqualTo(0.3);
		assertThat(MultiSeasonImmunity.relation(h3n2Future, MultiSeasonStrains.H3N2_2022_23, infection, p, order))
				.isCloseTo(0.12, within(1e-12));
		assertThat(MultiSeasonImmunity.relation(MultiSeasonStrains.H1N1PDM09_2023_24, h1n1Future, infection, p, order))
				.isCloseTo(0.15, within(1e-12));
		assertThat(MultiSeasonImmunity.relation(h3n2Future, h1n1Future, infection, p, order)).isZero();
		assertThat(MultiSeasonImmunity.relation(h3n2Future, h3n2Future, DiseaseStatus.seriouslySick, p, order)).isZero();
	}

	@Test
	void curvesReachTheEndOfTheRun() {
		assertThat(MultiSeasonImmunity.curveDays(1330)).containsExactly(0, 365, 730, 1095, 1460);
		assertThat(MultiSeasonImmunity.curveDays(1460)).containsExactly(0, 365, 730, 1095, 1460);
		assertThat(MultiSeasonImmunity.curveDays(1461)).endsWith(1825);
	}

	@Test
	void easterSunday() {
		assertThat(MultiSeasonPolicy.easterSunday(2025)).isEqualTo(LocalDate.parse("2025-04-20"));
		assertThat(MultiSeasonPolicy.easterSunday(2026)).isEqualTo(LocalDate.parse("2026-04-05"));
		assertThat(MultiSeasonPolicy.easterSunday(2027)).isEqualTo(LocalDate.parse("2027-03-28"));
		assertThat(MultiSeasonPolicy.easterSunday(2035)).isEqualTo(LocalDate.parse("2035-03-25"));
	}

	/** The last complete school year is repeated; the holidays the file has are kept. */
	@Test
	void holidaysAreRepeated() throws IOException {
		Path file = folder.resolve("holidays.tsv");
		Files.writeString(file, """
				school_year\tholiday\tfirst_day\tlast_day
				2024/25\tautumn\t2024-10-14\t2024-10-26
				2024/25\tchristmas\t2024-12-23\t2025-01-06
				2024/25\teaster\t2025-04-14\t2025-04-26
				2024/25\twhit_day\t2025-06-10\t2025-06-10
				2024/25\tsummer\t2025-07-14\t2025-08-26
				2025/26\tautumn\t2025-10-13\t2025-10-25
				2025/26\tchristmas\t2025-12-22\t2026-01-06
				2025/26\teaster\t2026-03-30\t2026-04-11
				""");
		List<Holiday> holidays = MultiSeasonPolicy.extended(MultiSeasonPolicy.readHolidays(file), LocalDate.parse("2027-05-23"));

		// 2025/26 keeps its own and gets the summer and the Whit day of 2024/25
		assertThat(holidays).filteredOn(h -> h.schoolYear().equals("2025/26")).extracting(Holiday::name)
				.containsExactly("autumn", "christmas", "easter", "whit_day", "summer");
		Holiday summer = holidays.stream().filter(h -> h.schoolYear().equals("2025/26") && h.name().equals("summer")).findFirst().orElseThrow();
		// same weekday (Monday) nearest the same date, same length
		assertThat(summer.first()).isEqualTo(LocalDate.parse("2026-07-13"));
		assertThat(summer.last()).isEqualTo(LocalDate.parse("2026-08-25"));

		// 2026/27 is the whole of 2024/25, the Easter-bound holidays moved with Easter (2025-04-20 -> 2027-03-28)
		Map<String, Holiday> next = new TreeMap<>();
		holidays.stream().filter(h -> h.schoolYear().equals("2026/27")).forEach(h -> next.put(h.name(), h));
		assertThat(next.keySet()).containsExactlyInAnyOrder("autumn", "christmas", "easter", "whit_day", "summer");
		assertThat(next.get("easter").first()).isEqualTo(LocalDate.parse("2027-03-22"));
		assertThat(next.get("whit_day").first()).isEqualTo(LocalDate.parse("2027-05-18"));
		assertThat(next.get("christmas").first().getDayOfWeek()).isEqualTo(LocalDate.parse("2024-12-23").getDayOfWeek());

		assertThat(holidays).isSortedAccordingTo((a, b) -> a.first().compareTo(b.first()));
	}

	@Test
	void writesTheEndOfTheScenario() throws IOException {
		Path yaml = folder.resolve("scenario.yaml");
		Files.writeString(yaml, "# end: comment\ncity: Köln\nstart: 2022-09-26\nend: 2026-05-17\n");
		new MultiSeasonHorizon(LocalDate.parse("2027-05-23"), List.of()).writeEnd(yaml);
		assertThat(Files.readString(yaml)).isEqualTo("# end: comment\ncity: Köln\nstart: 2022-09-26\nend: 2027-05-23\n");
	}
}
