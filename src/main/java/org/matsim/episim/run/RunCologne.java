package org.matsim.episim.run;

import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.util.Modules;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.matsim.core.config.Config;
import org.matsim.core.controler.OutputDirectoryHierarchy;
import org.matsim.core.controler.OutputDirectoryLogging;
import org.matsim.episim.EpisimModule;
import org.matsim.episim.EpisimRunner;
import org.matsim.episim.run.modules.InfluenzaScenario;
import org.matsim.episim.run.scenarios.ScenarioDescriptor;

import java.nio.file.Path;
import java.time.temporal.ChronoUnit;

/**
 * One simulation of the Cologne influenza scenario with its defaults, for debugging from the IDE: no batch, no
 * RunParallel, no post-processing, no SVN. Run it with the repository root as working directory, since the paths in the
 * config are relative to it.
 * <p>
 * Optional arguments: {@code [scenario folder] [days]}, default {@code Scenarios/Cologne-multiseason} and the whole run
 * of the scenario. The output goes to {@code output/debug/<scenario folder>} and is overwritten on every start.
 * Seed, infectiousness and everything else come from the scenario's config.xml.
 */
public final class RunCologne {

	private static final Logger log = LogManager.getLogger(RunCologne.class);

	private static final String DEFAULT_SCENARIO = "Scenarios/Cologne-multiseason";

	private RunCologne() {
	}

	public static void main(String[] args) throws Exception {

		Path scenario = Path.of(args.length > 0 ? args[0] : DEFAULT_SCENARIO);
		ScenarioDescriptor descriptor = ScenarioDescriptor.read(scenario);
		int days = args.length > 1 ? Integer.parseInt(args[1])
			: (int) ChronoUnit.DAYS.between(descriptor.start(), descriptor.end()) + 1;

		Injector injector = Guice.createInjector(Modules.override(new EpisimModule()).with(new InfluenzaScenario(scenario)));
		Config config = injector.getInstance(Config.class);

		String output = Path.of("output", "debug", scenario.getFileName().toString()).toString();
		config.controller().setOutputDirectory(output);
		config.controller().setOverwriteFileSetting(OutputDirectoryHierarchy.OverwriteFileSetting.deleteDirectoryIfExists);

		log.info("Running {} ({}) for {} days from {}, output in {}", descriptor.city(), scenario, days,
			descriptor.start(), output);

		OutputDirectoryLogging.initLoggingWithOutputDirectory(output);
		try {
			injector.getInstance(EpisimRunner.class).run(days);
		} finally {
			OutputDirectoryLogging.closeOutputDirLogging();
		}
	}
}
