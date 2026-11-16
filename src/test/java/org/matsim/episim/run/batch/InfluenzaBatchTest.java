package org.matsim.episim.run.batch;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@code --snapshot-dir} / {@code --snapshot-at}: parsing and resolution of the seed's snapshot, without simulating
 * (no events, no live SVN).
 */
public class InfluenzaBatchTest {

	@TempDir
	Path tmp;

	@AfterEach
	void clearProperties() {
		System.clearProperty(InfluenzaBatch.SNAPSHOT_DIR_PROPERTY);
		System.clearProperty(InfluenzaBatch.SNAPSHOT_AT_PROPERTY);
		System.clearProperty(InfluenzaBatch.ITERATIONS_PROPERTY);
	}

	private Path seedFolder(long seed, String gamma) throws IOException {
		return Files.createDirectories(tmp.resolve("seed_" + seed + "-gamma_" + gamma));
	}

	private void snapshot(Path folder, int iteration) throws IOException {
		Files.createFile(folder.resolve("episim-snapshot-" + String.format("%03d", iteration) + "-2023-0" + (iteration / 100 + 1) + "-01.zip"));
	}

	@Test
	void parseArguments_snapshotOptions() {
		InfluenzaBatch.Arguments arguments = InfluenzaBatch.parseArguments(
			new String[]{"--snapshot-dir", "/some/output", "--snapshot-at", "700"});
		assertThat(arguments.snapshotDir()).isEqualTo("/some/output");
		assertThat(arguments.snapshotAt()).isEqualTo(700);
	}

	@Test
	void parseArguments_snapshotAtWithoutDir_fails() {
		assertThatThrownBy(() -> InfluenzaBatch.parseArguments(new String[]{"--snapshot-at", "700"}))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("--snapshot-at needs --snapshot-dir");
	}

	@Test
	void snapshotFor_propertyUnset_returnsNull() {
		assertThat(InfluenzaBatch.snapshotFor(1)).isNull();
	}

	@Test
	void snapshotFor_picksLatestByDefault() throws IOException {
		Path folder = seedFolder(1, "0.5");
		snapshot(folder, 100);
		snapshot(folder, 200);
		System.setProperty(InfluenzaBatch.SNAPSHOT_DIR_PROPERTY, tmp.toString());

		Path resolved = InfluenzaBatch.snapshotFor(1);
		assertThat(resolved.getFileName().toString()).startsWith("episim-snapshot-200-");
	}

	@Test
	void snapshotFor_picksRequestedIteration() throws IOException {
		Path folder = seedFolder(1, "0.5");
		snapshot(folder, 100);
		snapshot(folder, 200);
		System.setProperty(InfluenzaBatch.SNAPSHOT_DIR_PROPERTY, tmp.toString());
		System.setProperty(InfluenzaBatch.SNAPSHOT_AT_PROPERTY, "100");

		Path resolved = InfluenzaBatch.snapshotFor(1);
		assertThat(resolved.getFileName().toString()).startsWith("episim-snapshot-100-");
	}

	@Test
	void snapshotFor_noFolderForSeed_fails() throws IOException {
		seedFolder(2, "0.5");
		System.setProperty(InfluenzaBatch.SNAPSHOT_DIR_PROPERTY, tmp.toString());

		assertThatThrownBy(() -> InfluenzaBatch.snapshotFor(1))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("seed 1");
	}

	@Test
	void snapshotFor_ambiguousGamma_fails() throws IOException {
		snapshot(seedFolder(1, "0.5"), 100);
		snapshot(seedFolder(1, "1.0"), 100);
		System.setProperty(InfluenzaBatch.SNAPSHOT_DIR_PROPERTY, tmp.toString());

		assertThatThrownBy(() -> InfluenzaBatch.snapshotFor(1))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("Several folders");
	}

	@Test
	void snapshotFor_requestedIterationMissing_fails() throws IOException {
		snapshot(seedFolder(1, "0.5"), 100);
		System.setProperty(InfluenzaBatch.SNAPSHOT_DIR_PROPERTY, tmp.toString());
		System.setProperty(InfluenzaBatch.SNAPSHOT_AT_PROPERTY, "200");

		assertThatThrownBy(() -> InfluenzaBatch.snapshotFor(1))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("No snapshot of iteration 200");
	}

	@Test
	void snapshotFor_targetIterationsNotAfterSnapshot_fails() throws IOException {
		snapshot(seedFolder(1, "0.5"), 200);
		System.setProperty(InfluenzaBatch.SNAPSHOT_DIR_PROPERTY, tmp.toString());
		System.setProperty(InfluenzaBatch.ITERATIONS_PROPERTY, "200");

		assertThatThrownBy(() -> InfluenzaBatch.snapshotFor(1))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("nothing to resume");
	}

	@Test
	void snapshotFor_targetIterationsAfterSnapshot_ok() throws IOException {
		snapshot(seedFolder(1, "0.5"), 200);
		System.setProperty(InfluenzaBatch.SNAPSHOT_DIR_PROPERTY, tmp.toString());
		System.setProperty(InfluenzaBatch.ITERATIONS_PROPERTY, "201");

		assertThat(InfluenzaBatch.snapshotFor(1)).isNotNull();
	}
}
