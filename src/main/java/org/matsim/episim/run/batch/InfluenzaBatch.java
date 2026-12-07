package org.matsim.episim.run.batch;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import com.fasterxml.jackson.dataformat.yaml.YAMLGenerator;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.google.inject.Module;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.matsim.core.config.Config;
import org.matsim.core.config.ConfigUtils;
import org.matsim.episim.BatchRun;
import org.matsim.episim.EpisimConfigGroup;
import org.matsim.episim.analysis.ExtractInfectionsByAge;
import org.matsim.episim.analysis.ExtractStatusByAgeGroup;
import org.matsim.episim.analysis.FilterEvents;
import org.matsim.episim.analysis.InfectionLocationsFromEvents;
import org.matsim.episim.analysis.OutputAnalysis;
import org.matsim.episim.analysis.RValuesFromEvents;
import org.matsim.episim.analysis.SecondaryAttackRateFromEvents;
import org.matsim.episim.VirusStrainConfigGroup;
import org.matsim.episim.model.VirusStrain;
import org.matsim.episim.run.modules.InfluenzaScenario;
import org.matsim.episim.run.scenarios.InfluenzaParameterisation;
import org.matsim.episim.run.scenarios.ScenarioDescriptor;
import org.matsim.run.BatchOutputPacker;
import org.matsim.run.RunParallel;
import picocli.CommandLine;

import javax.annotation.Nullable;
import java.io.File;
import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Base of the influenza batches: runs a batch for one or more scenario folders ({@code --scenario Scenarios/<City>}),
 * packs it for covid-sim and, if {@code EPISIM_OUTPUT} is an SVN working copy, commits the viewer packages.
 * The scenario comes from a system property because {@link #getMetadata()} gets no batch parameters.
 */
public abstract class InfluenzaBatch<P> implements BatchRun<P> {

	private static final Logger log = LogManager.getLogger(InfluenzaBatch.class);

	static final String PATHOGEN = InfluenzaParameterisation.INFLUENZA.getName();

	static final VirusStrain INFLUENZA_STRAIN = InfluenzaParameterisation.INFLUENZA_STRAIN;

	private static final int RUN_INDEX_WIDTH = 5;

	/** Comma-separated infectiousness values to run, set from {@code --infectiousness}; all grid values if unset. */
	static final String INFECTIOUSNESS_PROPERTY = "episim.infectiousness";

	/** Comma-separated values of the common calibration factor to run, set from {@code --gamma}; all grid values if unset. */
	static final String GAMMA_PROPERTY = "episim.gamma";

	/** Number of days to run, set from {@code --iterations}; the whole run of the scenario if unset. */
	static final String ITERATIONS_PROPERTY = "episim.iterations";

	/** Comma-separated seeds to run, the first {@code --seeds} of the batch's generated ones. */
	static final String SEEDS_PROPERTY = "episim.seeds";

	/** Seeds run without {@code --seeds}; batches generate up to {@code @GenerateSeeds} of them. */
	static final int DEFAULT_SEEDS = 2;

	/** Directory of a previous run's output to resume the seeds from, set from {@code --snapshot-dir}; no resume if unset. */
	static final String SNAPSHOT_DIR_PROPERTY = "episim.snapshotDir";

	/** Iteration to resume from, set from {@code --snapshot-at}; the latest snapshot of the seed's folder if unset. */
	static final String SNAPSHOT_AT_PROPERTY = "episim.snapshotAt";

	/** Name of a snapshot file written by {@link org.matsim.episim.EpisimRunner}, with the default {@code snapshotPrefix}. */
	private static final Pattern SNAPSHOT_FILE = Pattern.compile("episim-snapshot-(\\d+)-.*\\.zip");

	/**
	 * The parameter that a batch is calibrated by: the infectiousness of the pooled strain ({@link RunInfluenza}), or a common
	 * factor on the calibration parameter ({@link RunInfluenzaGamma}). A batch has the one whose name is a field of its params
	 * class.
	 */
	enum Calibration {
		INFECTIOUSNESS("infectiousness", "--infectiousness", INFECTIOUSNESS_PROPERTY),
		GAMMA("gamma", "--gamma", GAMMA_PROPERTY);

		private final String field;
		private final String option;
		private final String property;

		Calibration(String field, String option, String property) {
			this.field = field;
			this.option = option;
			this.property = property;
		}

		/** Name of the field of the params class, which carries the grid. */
		String field() {
			return field;
		}

		String option() {
			return option;
		}

		/** System property that holds the selected values. */
		String property() {
			return property;
		}

		static Calibration of(Class<?> params) {
			for (Calibration calibration : values()) {
				try {
					params.getField(calibration.field);
					return calibration;
				} catch (NoSuchFieldException e) {
					// try the next one
				}
			}
			throw new IllegalArgumentException(params.getName() + " has neither an infectiousness nor a gamma grid");
		}
	}

	private ScenarioDescriptor descriptor;

	protected Path scenarioDirectory() {
		return InfluenzaScenario.scenarioFromProperty();
	}

	protected InfluenzaScenario module() {
		return new InfluenzaScenario(scenarioDirectory());
	}

	protected final ScenarioDescriptor descriptor() {
		if (descriptor == null)
			descriptor = ScenarioDescriptor.read(scenarioDirectory());
		return descriptor;
	}

	/** Run name in the viewer and prefix of the run ids. */
	protected String runName() {
		return PATHOGEN;
	}

	@Nullable
	@Override
	public Module getBindings(int id, @Nullable P params) {
		return module();
	}

	@Override
	public Metadata getMetadata() {
		return Metadata.of(descriptor().city(), runName())
			.withEndDate(endDate().toString());
	}

	/** Last day that is run: the end of the scenario, or earlier if {@code --iterations} asked for a prefix of the run. */
	private LocalDate endDate() {
		String iterations = System.getProperty(ITERATIONS_PROPERTY);
		return iterations == null || iterations.isBlank() ? descriptor().end()
			: descriptor().start().plusDays(Integer.parseInt(iterations.strip()) - 1L);
	}

	@Override
	public LocalDate getDefaultStartDate() {
		return descriptor().start();
	}

	// no vaccination analyses (NoVaccination), no HospitalNumbersFromEvents (it resamples with SARS-CoV-2 parameters)
	@Override
	public Collection<OutputAnalysis> postProcessing() {
		String startDate = descriptor().start().toString();
		List<OutputAnalysis> analyses = new ArrayList<>(List.of(
			new InfectionLocationsFromEvents(),
			new RValuesFromEvents().withArgs("--start-date", startDate),
			// city is the district attribute of the population, as for BatchOutputPacker
			new ExtractInfectionsByAge().withArgs("--district", descriptor().city()),
			// by the age groups of the observed data (plots infByAge, symByAge and hospByAge): RKI IfSG notifications,
			// ICOSARI SARI; infectedButNotContagious is the first status of an infection
			new ExtractStatusByAgeGroup().withArgs("--district", descriptor().city(), "--status", "infectedButNotContagious",
				"--age-groups", "0,15,60"),
			new ExtractStatusByAgeGroup().withArgs("--district", descriptor().city(), "--status", "showingSymptoms",
				"--age-groups", "0,15,60"),
			new ExtractStatusByAgeGroup().withArgs("--district", descriptor().city(), "--status", "seriouslySick",
				"--age-groups", "0,5,15,35,60,80")));
		// SecondaryAttackRateFromEvents only counts the district Köln (hard-coded in matsim-episim-libs)
		if (descriptor().city().equals("Köln"))
			analyses.add(new SecondaryAttackRateFromEvents().withArgs("--start-date", startDate));
		analyses.add(new FilterEvents().withArgs());
		return analyses;
	}

	protected Config seasonConfig(long seed) {
		Config config = module().config();
		config.global().setRandomSeed(seed);
		Path snapshot = snapshotFor(seed);
		if (snapshot != null)
			ConfigUtils.addOrGetModule(config, EpisimConfigGroup.class).setStartFromSnapshot(snapshot.toString());
		return config;
	}

	/**
	 * Arguments: {@code --scenario <folder>} (repeated or comma-separated), {@code --seeds <number>},
	 * {@code --infectiousness <values>} or {@code --gamma <values>}, whichever the batch has (a subset of its grid),
	 * {@code --iterations <days>} (only the first days of the run, for example 238 for the first season of the multi-season
	 * scenario; the default is the whole run of the scenario), {@code --tasks <runs in parallel>},
	 * {@code --task-threads <threads per run>} (default: the available cores shared among the tasks, see
	 * {@link #defaultTaskThreads(int)}),
	 * {@code --resume <run directory>}: finishes a run whose simulations are done (post-processing, packing, commit)
	 * without simulating again; it needs the same scenarios, seeds, calibration values and iterations as the original run,
	 * and
	 * {@code --snapshot-dir <output directory of a previous run>} (optional; one scenario only): resumes every selected
	 * seed from the snapshot of {@code --snapshot-at} (the latest one of the seed's folder if omitted) instead of simulating
	 * it from the start, so a run does not have to redo years another run already covers. Each seed's folder,
	 * {@code seed_<seed>-gamma_<value>}, must exist exactly once directly below {@code --snapshot-dir} (point it at the
	 * {@code output} directory of the previous run) and contain a matching snapshot; missing or ambiguous ones fail before
	 * simulating. The calibration value, vaccination switch and every other part of the config are those of the run being
	 * started, not of the snapshot (D5/6.1 of {@code docs/influenza-multiseasonal.md}): to continue the same scenario rather
	 * than diverge from it, give it the same values as the previous run.
	 * With several scenarios each gets a subfolder in the output directories, and covid-sim shows
	 * {@code .../output-vis-no-seeds} as one dashboard with a tab per city. Nothing is committed unless all succeed.
	 */
	protected static void runBatch(Class<? extends InfluenzaBatch<?>> setup, Class<?> params, String[] args, String label)
		throws IOException, InterruptedException {

		Calibration calibration = Calibration.of(params);
		Arguments arguments = parseArguments(args);
		String selected = arguments.selection(calibration);
		System.setProperty(SEEDS_PROPERTY, seeds(params, arguments.seeds() != null ? arguments.seeds() : DEFAULT_SEEDS));
		if (selected != null)
			System.setProperty(calibration.property(), checkGrid(params, calibration, selected));
		if (arguments.snapshotDir() != null) {
			System.setProperty(SNAPSHOT_DIR_PROPERTY, arguments.snapshotDir());
			if (arguments.snapshotAt() != null)
				System.setProperty(SNAPSHOT_AT_PROPERTY, Integer.toString(arguments.snapshotAt()));
			else
				System.clearProperty(SNAPSHOT_AT_PROPERTY);
		} else {
			System.clearProperty(SNAPSHOT_DIR_PROPERTY);
			System.clearProperty(SNAPSHOT_AT_PROPERTY);
		}

		List<Path> scenarios = arguments.scenarios();
		if (scenarios.isEmpty())
			scenarios = List.of(InfluenzaScenario.scenarioFromProperty());

		// fail before simulating, not after hours
		List<ScenarioDescriptor> descriptors = new ArrayList<>();
		// without the option each scenario runs its configured value, which is still a parameter of the run
		List<String> configuredValues = new ArrayList<>();
		List<Integer> iterations = new ArrayList<>();
		for (Path scenario : scenarios) {
			descriptors.add(descriptor(setup, scenario));
			iterations.add(iterationsOf(arguments.iterations(), descriptors.get(descriptors.size() - 1)));
			configuredValues.add(selected == null
				? checkGrid(params, calibration, configuredCalibration(setup, calibration)) : selected);
		}

		boolean multiCity = descriptors.size() > 1;
		if (multiCity) {
			long distinct = descriptors.stream().map(InfluenzaBatch::subfolder).distinct().count();
			if (distinct != descriptors.size())
				throw new IllegalArgumentException("Scenario folders must have distinct names: " + scenarios);
			if (arguments.snapshotDir() != null)
				throw new IllegalArgumentException("--snapshot-dir is not supported with several --scenario");
		}

		int threads = arguments.taskThreads() != null ? arguments.taskThreads() : defaultTaskThreads(arguments.tasks());
		if (arguments.resume() == null)
			log.info("Running {} simulations in parallel with {} threads each ({} cores available)",
				arguments.tasks(), threads, Runtime.getRuntime().availableProcessors());

		String configuredOutput = System.getenv("EPISIM_OUTPUT");
		OutputPaths paths = arguments.resume() != null ? existingOutputPaths(configuredOutput, arguments.resume())
			: createOutputPaths(configuredOutput);

		for (int i = 0; i < descriptors.size(); i++) {
			ScenarioDescriptor descriptor = descriptors.get(i);
			System.setProperty(InfluenzaScenario.SCENARIO_PROPERTY, descriptor.directory().toString());
			System.setProperty(calibration.property(), configuredValues.get(i));
			if (arguments.iterations() == null)
				System.clearProperty(ITERATIONS_PROPERTY);
			else
				System.setProperty(ITERATIONS_PROPERTY, Integer.toString(iterations.get(i)));
			OutputPaths scenarioPaths = multiCity ? paths.forScenario(subfolder(descriptor)) : paths;
			String scenarioLabel = "Influenza " + descriptor.city() + " " + label;
			if (arguments.resume() == null)
				runScenario(setup, params, descriptor, scenarioPaths, arguments.tasks(), threads, iterations.get(i), false, scenarioLabel);
			else if (isPacked(scenarioPaths))
				log.info("{} is packed already, skipping", scenarioPaths.simulation());
			else
				runScenario(setup, params, descriptor, scenarioPaths, arguments.tasks(), threads, iterations.get(i), true, scenarioLabel);
		}

		String cities = descriptors.stream().map(ScenarioDescriptor::city).collect(Collectors.joining(" + "));
		if (configuredOutput != null && !configuredOutput.isBlank())
			maybeCommitToSvn(Path.of(configuredOutput.strip()), paths, "Influenza " + cities + " " + label);
	}

	private static void runScenario(Class<? extends InfluenzaBatch<?>> setup, Class<?> params, ScenarioDescriptor descriptor,
									OutputPaths paths, int tasks, int threads, int iterations, boolean postOnly, String label) throws IOException {

		ZonedDateTime startedAt = ZonedDateTime.now();
		Path output = paths.simulation();

		List<String> runArgs = new ArrayList<>(List.of(
			"--output", output.toString(),
			RunParallel.OPTION_SETUP, setup.getName(),
			RunParallel.OPTION_PARAMS, params.getName(),
			RunParallel.OPTION_TASKS, Integer.toString(tasks),
			RunParallel.OPTION_TASK_THREADS, Integer.toString(threads),
			RunParallel.OPTION_ITERATIONS, Integer.toString(iterations),
			RunParallel.OPTION_METADATA));
		if (postOnly) {
			if (!Files.isDirectory(output))
				throw new IllegalArgumentException("Nothing to resume in " + output);
			runArgs.add(RunParallel.OPTION_POST_ONLY);
		}

		int exitCode = new CommandLine(new RunParallel<>()).execute(runArgs.toArray(String[]::new));
		if (exitCode != 0)
			throw new IllegalStateException(label + " failed with exit code " + exitCode);

		// the thread count changes the random streams, so it belongs to the run; irrelevant when only post-processing
		writeRunNotes(output, label, setup, postOnly ? null : threads, startedAt, ZonedDateTime.now());
		enrichMetadata(output.resolve("metadata.yaml"), descriptor, copyObservedData(output, descriptor));
		new BatchOutputPacker(output, paths.visualizationWithSeeds(), descriptor.city(), true).pack();
		new BatchOutputPacker(output, paths.visualizationWithoutSeeds(), descriptor.city(), false).pack();
	}

	private static ScenarioDescriptor descriptor(Class<? extends InfluenzaBatch<?>> setup, Path scenario) {
		System.setProperty(InfluenzaScenario.SCENARIO_PROPERTY, scenario.toString());
		ScenarioDescriptor descriptor = instantiate(setup).descriptor();
		if (!Files.isRegularFile(descriptor.config()))
			throw new IllegalArgumentException("No " + ScenarioDescriptor.CONFIG_FILE_NAME + " in " + descriptor.directory()
				+ "; run the scenario's GenerateInfluenzaConfig first");
		return descriptor;
	}

	private static String subfolder(ScenarioDescriptor descriptor) {
		return descriptor.directory().toAbsolutePath().normalize().getFileName().toString();
	}

	/**
	 * The number of days to run: the whole run of the scenario unless {@code --iterations} asks for fewer.
	 *
	 * @throws IllegalArgumentException if the request is below 1 or beyond the run of the scenario
	 */
	static int iterationsOf(@Nullable Integer requested, ScenarioDescriptor descriptor) {
		if (requested == null)
			return descriptor.iterations();
		if (requested < 1 || requested > descriptor.iterations())
			throw new IllegalArgumentException("--iterations " + requested + " is not between 1 and " + descriptor.iterations()
				+ ", the days of the run of " + descriptor.directory());
		return requested;
	}

	record Arguments(List<Path> scenarios, @Nullable Integer seeds, @Nullable String infectiousness, @Nullable String gamma,
					 @Nullable Integer iterations, int tasks, @Nullable Integer taskThreads, @Nullable String resume,
					 @Nullable String snapshotDir, @Nullable Integer snapshotAt) {

		/**
		 * The values given for the calibration of the batch, {@code null} if none; an option of the other calibration is an
		 * error, since it would be ignored.
		 */
		@Nullable
		String selection(Calibration calibration) {
			String other = calibration == Calibration.INFECTIOUSNESS ? gamma : infectiousness;
			Calibration otherCalibration = calibration == Calibration.INFECTIOUSNESS ? Calibration.GAMMA : Calibration.INFECTIOUSNESS;
			if (other != null)
				throw new IllegalArgumentException("This batch has no " + otherCalibration.field() + " grid; use "
					+ calibration.option() + " instead of " + otherCalibration.option());
			return calibration == Calibration.INFECTIOUSNESS ? infectiousness : gamma;
		}
	}

	/**
	 * Threads per simulation if {@code --task-threads} is not given: the available cores shared among the tasks, at
	 * least 2 because with a single thread the contact model checks infections immediately instead of at the end of
	 * the day, which is different dynamics. Note that the thread count changes the random streams of a run.
	 */
	static int defaultTaskThreads(int tasks) {
		return Math.max(2, Runtime.getRuntime().availableProcessors() / tasks);
	}

	static Arguments parseArguments(String[] args) {
		List<Path> scenarios = new ArrayList<>();
		Integer seeds = null;
		String infectiousness = null;
		String gamma = null;
		Integer iterations = null;
		String resume = null;
		Integer taskThreads = null;
		String snapshotDir = null;
		Integer snapshotAt = null;
		int tasks = 1;
		for (int i = 0; i < args.length; i += 2) {
			if (i + 1 == args.length)
				throw usage(args);
			String value = args[i + 1];
			switch (args[i]) {
				case "--scenario" -> {
					for (String folder : value.split(","))
						if (!folder.isBlank())
							scenarios.add(Path.of(folder.strip()));
				}
				case "--seeds" -> seeds = Integer.parseInt(value);
				case "--infectiousness" -> infectiousness = value;
				case "--gamma" -> gamma = value;
				case "--iterations" -> iterations = Integer.parseInt(value);
				case "--tasks" -> tasks = Integer.parseInt(value);
				case "--task-threads" -> taskThreads = Integer.parseInt(value);
				case "--resume" -> resume = value;
				case "--snapshot-dir" -> snapshotDir = value;
				case "--snapshot-at" -> snapshotAt = Integer.parseInt(value);
				default -> throw usage(args);
			}
		}
		if (tasks < 1)
			throw new IllegalArgumentException("--tasks must be at least 1");
		// see defaultTaskThreads why 1 is not allowed
		if (taskThreads != null && taskThreads < 2)
			throw new IllegalArgumentException("--task-threads must be at least 2");
		if (snapshotAt != null && snapshotDir == null)
			throw new IllegalArgumentException("--snapshot-at needs --snapshot-dir");
		return new Arguments(scenarios, seeds, infectiousness, gamma, iterations, tasks, taskThreads, resume, snapshotDir, snapshotAt);
	}

	private static IllegalArgumentException usage(String[] args) {
		return new IllegalArgumentException("Unexpected arguments " + String.join(" ", args)
			+ "; usage: --scenario Scenarios/<City> [--scenario ...] [--seeds N] [--infectiousness 0.3,0.35 | --gamma 0.8,1.0] [--iterations N] [--tasks N]"
			+ " [--task-threads N] [--resume <run dir>] [--snapshot-dir <output dir of a previous run>] [--snapshot-at N]");
	}

	/**
	 * The snapshot to resume this seed from, set by {@code --snapshot-dir} (and {@code --snapshot-at}); {@code null} if
	 * {@code --snapshot-dir} was not given.
	 *
	 * @throws IllegalArgumentException if the seed's folder below {@code --snapshot-dir} is missing or not unique, it has
	 *                                   no snapshot of the requested iteration (or none at all, if unset), or the snapshot
	 *                                   is not before the run's last iteration
	 */
	static Path snapshotFor(long seed) {
		String dir = System.getProperty(SNAPSHOT_DIR_PROPERTY);
		if (dir == null || dir.isBlank())
			return null;
		Path snapshotDir = Path.of(dir);

		String prefix = "seed_" + seed + "-gamma_";
		List<Path> matches;
		try (Stream<Path> entries = Files.list(snapshotDir)) {
			matches = entries.filter(Files::isDirectory)
				.filter(p -> p.getFileName().toString().startsWith(prefix))
				.sorted()
				.toList();
		} catch (IOException e) {
			throw new IllegalArgumentException("--snapshot-dir " + snapshotDir + " could not be read: " + e.getMessage());
		}
		if (matches.isEmpty())
			throw new IllegalArgumentException("No " + prefix + "* folder for seed " + seed + " in --snapshot-dir " + snapshotDir);
		if (matches.size() > 1)
			throw new IllegalArgumentException("Several folders for seed " + seed + " in --snapshot-dir " + snapshotDir + ": "
				+ matches + "; point --snapshot-dir at a run with one gamma for this seed");

		String atProperty = System.getProperty(SNAPSHOT_AT_PROPERTY);
		Integer at = (atProperty == null || atProperty.isBlank()) ? null : Integer.parseInt(atProperty);
		Path snapshot = latestSnapshot(matches.get(0), at);

		String iterationsProperty = System.getProperty(ITERATIONS_PROPERTY);
		if (iterationsProperty != null && !iterationsProperty.isBlank()
			&& Integer.parseInt(iterationsProperty) <= iterationOf(snapshot))
			throw new IllegalArgumentException("--iterations " + iterationsProperty + " is not after the snapshot "
				+ snapshot + " (iteration " + iterationOf(snapshot) + "); nothing to resume");

		return snapshot;
	}

	/** The snapshot of the given iteration in the seed's folder, or the latest one if {@code at} is {@code null}. */
	private static Path latestSnapshot(Path seedFolder, @Nullable Integer at) {
		List<Path> snapshots;
		try (Stream<Path> entries = Files.list(seedFolder)) {
			snapshots = entries.filter(p -> SNAPSHOT_FILE.matcher(p.getFileName().toString()).matches()).toList();
		} catch (IOException e) {
			throw new IllegalArgumentException("Snapshots of " + seedFolder + " could not be read: " + e.getMessage());
		}
		if (snapshots.isEmpty())
			throw new IllegalArgumentException("No snapshot in " + seedFolder);

		if (at == null)
			return snapshots.stream().max(Comparator.comparingInt(InfluenzaBatch::iterationOf)).orElseThrow();

		return snapshots.stream().filter(p -> iterationOf(p) == at).findFirst()
			.orElseThrow(() -> new IllegalArgumentException("No snapshot of iteration " + at + " in " + seedFolder
				+ "; available: " + snapshots.stream().map(InfluenzaBatch::iterationOf).sorted().toList()));
	}

	/** The iteration a snapshot file was written at, from its file name. */
	private static int iterationOf(Path snapshot) {
		Matcher matcher = SNAPSHOT_FILE.matcher(snapshot.getFileName().toString());
		if (!matcher.matches())
			throw new IllegalStateException(snapshot + " does not match the snapshot file name pattern " + SNAPSHOT_FILE);
		return Integer.parseInt(matcher.group(1));
	}

	/** Whether this seed is one of the first {@code --seeds}; batches return no config otherwise. */
	protected static boolean isSelectedSeed(long seed) {
		String selection = System.getProperty(SEEDS_PROPERTY);
		return selection == null || selection.isBlank()
			|| Arrays.stream(selection.split(",")).map(Long::parseLong).anyMatch(s -> s == seed);
	}

	/** The first {@code count} seeds that {@code @GenerateSeeds} of the params class generates, comma-separated. */
	private static String seeds(Class<?> params, int count) {
		GenerateSeeds generated;
		try {
			generated = params.getField("seed").getAnnotation(GenerateSeeds.class);
		} catch (NoSuchFieldException e) {
			generated = null;
		}
		if (generated == null)
			throw new IllegalArgumentException(params.getName() + " generates no seeds");
		if (count < 1 || count > generated.value())
			throw new IllegalArgumentException("--seeds must be between 1 and " + generated.value());

		// the same sequence BatchRun.prepare generates
		Random rnd = new Random(generated.seed());
		List<String> seeds = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			long seed = rnd.nextLong();
			seeds.add(Long.toString(i == 0 ? generated.first() : seed));
		}
		return String.join(",", seeds);
	}

	/** Whether this infectiousness was asked for with {@code --infectiousness}; batches return no config otherwise. */
	protected static boolean isSelectedInfectiousness(double infectiousness) {
		return isSelected(INFECTIOUSNESS_PROPERTY, infectiousness);
	}

	/** Whether this factor was asked for with {@code --gamma}; batches return no config otherwise. */
	protected static boolean isSelectedGamma(double gamma) {
		return isSelected(GAMMA_PROPERTY, gamma);
	}

	private static boolean isSelected(String property, double value) {
		String selection = System.getProperty(property);
		return selection == null || selection.isBlank()
			|| parseValues(selection).stream().anyMatch(v -> Math.abs(v - value) < 1e-9);
	}

	/**
	 * The value of the calibration that the config of the scenario, named by the scenario property, stands for: the
	 * infectiousness of the pooled strain, or 1.0 for the factor (the config holds the calibration parameter itself).
	 */
	private static String configuredCalibration(Class<? extends InfluenzaBatch<?>> setup, Calibration calibration) {
		if (calibration == Calibration.GAMMA)
			return "1.0";
		Config config = instantiate(setup).module().config();
		return Double.toString(ConfigUtils.addOrGetModule(config, VirusStrainConfigGroup.class)
			.getParams(INFLUENZA_STRAIN).getInfectiousness());
	}

	/** Checks the values against the grid of the params class, so a typo fails before simulating. */
	private static String checkGrid(Class<?> params, Calibration calibration, String selection) {
		Parameter grid;
		try {
			grid = params.getField(calibration.field()).getAnnotation(Parameter.class);
		} catch (NoSuchFieldException e) {
			grid = null;
		}
		if (grid == null)
			throw new IllegalArgumentException(params.getName() + " has no " + calibration.field() + " grid");

		List<Double> values = parseValues(selection);
		for (double value : values)
			if (Arrays.stream(grid.value()).noneMatch(v -> Math.abs(v - value) < 1e-9))
				throw new IllegalArgumentException(calibration.field() + " " + value + " is not on the grid " + Arrays.toString(grid.value())
					+ "; give " + calibration.option() + " with values of the grid");
		return selection;
	}

	private static List<Double> parseValues(String values) {
		return Arrays.stream(values.split(",")).map(String::strip).filter(v -> !v.isEmpty()).map(Double::parseDouble).toList();
	}

	private static InfluenzaBatch<?> instantiate(Class<? extends InfluenzaBatch<?>> setup) {
		try {
			return setup.getDeclaredConstructor().newInstance();
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("Could not create " + setup.getName(), e);
		}
	}

	/** Copies the observed data into the output; format of the entries: covid-sim src/util/observedData.ts. */
	private static List<Map<String, Object>> copyObservedData(Path output, ScenarioDescriptor descriptor) throws IOException {
		Path directory = Files.createDirectories(output.resolve(BatchOutputPacker.OBSERVED_DIRECTORY));

		List<Map<String, Object>> observed = new ArrayList<>();
		for (ScenarioDescriptor.Observed data : descriptor.observed()) {
			Path source = descriptor.observedFile(data);
			Path fileName = source.getFileName();
			Files.copy(source, directory.resolve(fileName), StandardCopyOption.REPLACE_EXISTING);

			Map<String, Object> definition = new LinkedHashMap<>();
			definition.put("name", data.name());
			definition.put("url", BatchOutputPacker.OBSERVED_DIRECTORY + "/" + fileName);
			definition.put("date", "week");
			definition.put("value", data.value());
			definition.put("period", "week");
			definition.put("unit", data.unit());
			if (data.unit().equals("count"))
				definition.put("population", data.population());
			definition.put("plots", data.plots());
			if (data.group() != null)
				definition.put("group", data.group());
			observed.add(definition);
		}
		return observed;
	}

	private static void enrichMetadata(Path metadataFile, ScenarioDescriptor descriptor, List<Map<String, Object>> observed)
		throws IOException {
		ObjectMapper mapper = new ObjectMapper(new YAMLFactory()
			.enable(YAMLGenerator.Feature.MINIMIZE_QUOTES))
			.registerModule(new JavaTimeModule())
			.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

		Map<String, Object> metadata = mapper.readValue(metadataFile.toFile(), new TypeReference<LinkedHashMap<String, Object>>() {
		});
		metadata.put("pathogen", PATHOGEN);
		metadata.put("country", descriptor.country());
		metadata.put("region", descriptor.region());
		metadata.put("city", descriptor.city());
		metadata.put("observed", observed);
		mapper.writeValue(metadataFile.toFile(), metadata);
	}

	/** Commits the viewer packages if {@code root} is versioned; the raw output stays local. */
	private static void maybeCommitToSvn(Path root, OutputPaths paths, String label) throws IOException, InterruptedException {
		if (!isVersioned(root)) {
			log.info("{} is not a versioned directory of an SVN working copy, skipping svn upload", root);
			return;
		}

		Path runDirectory = paths.runDirectory();
		Path commitTarget = runDirectory;
		for (Path dir = runDirectory.getParent(); dir != null && !dir.equals(root); dir = dir.getParent()) {
			if (!isVersioned(dir))
				commitTarget = dir;
		}

		runSvn("add", "--parents", "--force",
			paths.visualizationWithSeeds().toString(), paths.visualizationWithoutSeeds().toString());
		String message = label + " " + root.relativize(runDirectory) + " (viewer packages)";
		runSvn("commit", "-m", message, commitTarget.toString());
		log.info("Committed viewer packages of {} to SVN", runDirectory);
	}

	private static boolean isVersioned(Path path) {
		try {
			Process process = new ProcessBuilder("svn", "info", path.toString())
				.redirectOutput(ProcessBuilder.Redirect.DISCARD)
				.redirectError(ProcessBuilder.Redirect.DISCARD)
				.start();
			return process.waitFor() == 0;
		} catch (IOException e) {
			// svn CLI not installed
			return false;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return false;
		}
	}

	/** Credentials from {@code SVN_USERNAME} and {@code SVN_PASSWORD_FILE} if set, otherwise from svn's own cache. */
	private static void runSvn(String... args) throws IOException, InterruptedException {
		List<String> command = new ArrayList<>(List.of("svn", "--non-interactive"));
		String username = System.getenv("SVN_USERNAME");
		String passwordFile = System.getenv("SVN_PASSWORD_FILE");
		if (username != null && !username.isBlank())
			command.addAll(List.of("--username", username, "--no-auth-cache"));
		if (passwordFile != null && !passwordFile.isBlank())
			command.add("--password-from-stdin");
		command.addAll(List.of(args));

		ProcessBuilder builder = new ProcessBuilder(command).inheritIO();
		if (passwordFile != null && !passwordFile.isBlank())
			builder.redirectInput(new File(passwordFile));
		Process process = builder.start();
		int exit = process.waitFor();
		if (exit != 0)
			throw new IllegalStateException("svn " + String.join(" ", args) + " failed with exit code " + exit);
	}

	private static void writeRunNotes(Path output, String label, Class<?> setup, @Nullable Integer threads,
									  ZonedDateTime startedAt, ZonedDateTime finishedAt) throws IOException {
		String notes = """
			# %s

			This MATSim Episim batch was generated by `%s`.

			- Started by: `%s`
			- Host: `%s`
			- Threads per simulation: `%s`
			- Started at: `%s`
			- Finished at: `%s`
			- Duration: `%s`
			""".formatted(
			label,
			setup.getSimpleName(),
			System.getProperty("user.name", "unknown"),
			resolveHostName(),
			threads != null ? threads : "not simulated (resumed)",
			DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(startedAt),
			DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(finishedAt),
			Duration.between(startedAt, finishedAt)
		);
		Files.writeString(output.resolve("notes.md"), notes, StandardCharsets.UTF_8);
	}

	private static String resolveHostName() {
		String configuredHost = System.getenv("HOSTNAME");
		if (configuredHost != null && !configuredHost.isBlank()) return configuredHost;
		try {
			return InetAddress.getLocalHost().getHostName();
		} catch (UnknownHostException ignored) {
			return "unknown";
		}
	}

	private static OutputPaths createOutputPaths(String configuredOutput) throws IOException {
		if (configuredOutput == null || configuredOutput.isBlank())
			return new OutputPaths(
				Path.of("output"),
				Path.of("output-vis-keep-seeds"),
				Path.of("output-vis-no-seeds"),
				Path.of(".")
			);

		Path runDirectory = createNextRunDirectory(Path.of(configuredOutput.strip()));
		return new OutputPaths(
			runDirectory.resolve("output"),
			runDirectory.resolve("output-vis-keep-seeds"),
			runDirectory.resolve("output-vis-no-seeds"),
			runDirectory
		);
	}

	/** An existing run directory, absolute or relative to {@code EPISIM_OUTPUT}. */
	private static OutputPaths existingOutputPaths(String configuredOutput, String resume) {
		Path runDirectory = Path.of(resume);
		if (!runDirectory.isAbsolute() && configuredOutput != null && !configuredOutput.isBlank())
			runDirectory = Path.of(configuredOutput.strip()).resolve(resume);
		if (!Files.isDirectory(runDirectory.resolve("output")))
			throw new IllegalArgumentException("No run to resume in " + runDirectory);
		return new OutputPaths(runDirectory.resolve("output"), runDirectory.resolve("output-vis-keep-seeds"),
			runDirectory.resolve("output-vis-no-seeds"), runDirectory);
	}

	/** Both viewer packages written; a partial one has to be removed before resuming. */
	private static boolean isPacked(OutputPaths paths) {
		boolean withSeeds = Files.exists(paths.visualizationWithSeeds().resolve("metadata.yaml"));
		boolean withoutSeeds = Files.exists(paths.visualizationWithoutSeeds().resolve("metadata.yaml"));
		if (withSeeds != withoutSeeds)
			throw new IllegalStateException("Only one viewer package of " + paths.simulation() + " exists; remove it and resume");
		return withSeeds;
	}

	private static Path createNextRunDirectory(Path outputRoot) throws IOException {
		Path dateDirectory = Files.createDirectories(outputRoot.resolve(LocalDate.now().toString()));
		int nextIndex;
		try (var entries = Files.list(dateDirectory)) {
			nextIndex = entries
				.filter(Files::isDirectory)
				.mapToInt(InfluenzaBatch::parseRunIndex)
				.max()
				.orElse(0) + 1;
		}

		while (true) {
			Path runDirectory = dateDirectory.resolve(
				String.format(Locale.ROOT, "%0" + RUN_INDEX_WIDTH + "d", nextIndex));
			try {
				return Files.createDirectory(runDirectory);
			} catch (FileAlreadyExistsException ignored) {
				nextIndex++;
			}
		}
	}

	private static int parseRunIndex(Path directory) {
		try {
			String name = directory.getFileName().toString();
			return name.chars().allMatch(Character::isDigit) ? Integer.parseInt(name) : -1;
		} catch (NumberFormatException ignored) {
			return -1;
		}
	}

	private record OutputPaths(
		Path simulation,
		Path visualizationWithSeeds,
		Path visualizationWithoutSeeds,
		Path runDirectory
	) {
		OutputPaths forScenario(String subfolder) {
			return new OutputPaths(simulation.resolve(subfolder), visualizationWithSeeds.resolve(subfolder),
				visualizationWithoutSeeds.resolve(subfolder), runDirectory);
		}
	}

}
