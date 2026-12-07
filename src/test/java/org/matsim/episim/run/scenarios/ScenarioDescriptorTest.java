package org.matsim.episim.run.scenarios;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ScenarioDescriptorTest {

	@TempDir
	Path folder;

	/** Every scenario of the repository reads, so its observed files have the columns scenario.yaml names. */
	@Test
	void allScenariosRead() throws IOException {
		try (Stream<Path> scenarios = Files.list(Path.of("Scenarios"))) {
			List<Path> withYaml = scenarios.filter(s -> Files.isRegularFile(s.resolve(ScenarioDescriptor.FILE_NAME))).toList();
			assertThat(withYaml).isNotEmpty();
			for (Path scenario : withYaml)
				ScenarioDescriptor.read(scenario);
		}
	}

	@Test
	void multiSeasonScenariosHaveObservedDataByAgeGroup() {
		for (String scenario : List.of("Cologne-multiseason", "Berlin-multiseason")) {
			ScenarioDescriptor descriptor = ScenarioDescriptor.read(Path.of("Scenarios", scenario));
			// the groups are the column labels of ExtractStatusByAgeGroup with the age groups of InfluenzaBatch
			assertThat(groups(descriptor, "infByAge")).containsExactly("0-14", "15-59", "60+");
			assertThat(groups(descriptor, "symByAge")).containsExactly("0-14", "15-59", "60+");
			assertThat(groups(descriptor, "hospByAge")).containsExactly("0-4", "5-14", "15-34", "35-59", "60-79", "80+");
		}
	}

	@Test
	void missingColumnFails() throws IOException {
		Files.writeString(folder.resolve("data.tsv"), "# comment\nweek\tcases\n2022-W40\t1\n");
		Files.writeString(folder.resolve(ScenarioDescriptor.FILE_NAME), String.join("\n",
			"city: Köln", "country: DE", "region: NRW", "observed:",
			"  - name: x", "    file: data.tsv", "    value: incidence", "    unit: per100k", "    plot: casCom"));
		assertThatThrownBy(() -> ScenarioDescriptor.read(folder))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("needs the columns week and incidence");
	}

	@Test
	void plotListsSeveralPlots() {
		ScenarioDescriptor.Observed observed = new ScenarioDescriptor.Observed("x", "data.tsv", "0-14", "per100k", null,
			"infByAge, symByAge", "0-14");
		assertThat(observed.plots()).containsExactly("infByAge", "symByAge");
	}

	private static List<String> groups(ScenarioDescriptor descriptor, String plot) {
		return descriptor.observed().stream().filter(o -> o.plots().contains(plot)).map(ScenarioDescriptor.Observed::group).toList();
	}
}
