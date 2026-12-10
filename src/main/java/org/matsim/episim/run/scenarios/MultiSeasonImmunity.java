package org.matsim.episim.run.scenarios;

import org.matsim.core.config.Config;
import org.matsim.core.config.ConfigUtils;
import org.matsim.episim.EpisimPerson.DiseaseStatus;
import org.matsim.episim.ImmunityConfigGroup;
import org.matsim.episim.VaccinationConfigGroup;
import org.matsim.episim.model.VaccinationType;
import org.matsim.episim.run.modules.PriorImmunityConfigGroup;
import org.matsim.episim.ProtectionCurve;
import org.matsim.episim.model.VirusStrain;
import org.matsim.episim.run.scenarios.InfluenzaParameterisation.StrainSpec;

import java.util.List;
import java.util.Map;

/**
 * The {@code immunity} group of the multi-season influenza scenario (docs/influenza-multiseasonal.md, section 3; decisions
 * D2, D4; assumptions A3 to A5, A10 to A16).
 *
 * <p>For every source strain (an infection), every target strain and every target status a curve of the protection over the
 * days since the infection, from the rule</p>
 *
 * <pre>protection(S -> T, status, day) = r(S, T, status) * H(S)(day)</pre>
 *
 * <p>{@code H} is the protection after a natural infection with a strain of the subtype of {@code S}: the peak, which then
 * halves every half-life of the subtype. {@code r} is the relation of the two strains, in [0, 1]. The curve is written every
 * 365 days ({@link #curveDays(int)}), rounded to four decimals; after the last point the value is held, and the last point
 * lies on or beyond the end of the run.</p>
 *
 * <p>Within a lineage the strains form a chain in the order of the seasons, and {@code r} of two of them is the product of
 * the steps between them: A(H3N2) 2022/23 to subclade K {@code driftK}, the two A(H1N1)pdm09 strains {@code h1n1Pair},
 * every step to a strain of a season after 2025/26 {@code futureDrift} (a new drifted variant of its lineage).</p>
 *
 * <p>Only protection against infection and against showing symptoms is modelled; protection against the later statuses is
 * zero (A14). Everything here is a placeholder unless the decision log names a source.</p>
 */
public final class MultiSeasonImmunity {

	/** Days since the infection at which a curve of the four seasons has a point; the last one is beyond their 1,330 days. */
	public static final int[] CURVE_DAYS = curveDays(MultiSeasonHorizon.KNOWN.days());

	/**
	 * The product of the earlier B/Victoria exposure of the population (D17): not a vaccine of the run, but the way to give agents
	 * immunity on the first day; see {@code PriorImmunityModel}.
	 */
	public static final VaccinationType PRIOR_B = VaccinationType.of("priorB");

	/** Statuses against which the model protects (A14): infection and showing symptoms. */
	private static final List<DiseaseStatus> PROTECTED = List.of(DiseaseStatus.infectedButNotContagious, DiseaseStatus.showingSymptoms);

	/**
	 * The parameters of the rule; {@link #defaults()} are the values of the decision log, the others are the sensitivity cases.
	 *
	 * @param peak                     {@code P0}, protection against infection right after an infection (A11)
	 * @param halfLifeH3n2Years        half-life of the protection after an A(H3N2) infection (Ranjeva 2019, adults)
	 * @param halfLifeH1n1Years        half-life after an A(H1N1)pdm09 infection (Ranjeva 2019, adults)
	 * @param halfLifeBvicYears        half-life after a B/Victoria infection, taken equal to A(H1N1)pdm09 (A12)
	 * @param driftK                   {@code r} between {@code H3N2_2022_23} and subclade K, both directions (A5)
	 * @param h1n1Pair                 {@code r} between the two A(H1N1)pdm09 strains, both directions (A3)
	 * @param heterosubtypicSymptoms   {@code r} for protection against showing symptoms between A(H3N2) and A(H1N1)pdm09, all
	 *                                 pairs and both directions; zero in the base run (D2)
	 * @param futureDrift              {@code r} of a step to the strain of a season after 2025/26 from the strain before it in its
	 *                                 lineage, both directions
	 * @param combinator               how the protection of several infections of one person is combined (A15)
	 * @param priorBMaxShare           share of the agents of age {@code priorBRampAge} and older who carry B/Victoria immunity on
	 *                                 the first day; the share rises linearly from 0 at age 0 (D17, A39); 0 switches it off
	 * @param priorBRampAge            age at which the share reaches its maximum
	 * @param priorBYears              years between the earlier B/Victoria exposure and the first day; the protection of the
	 *                                 product starts at what an infection that long ago has left
	 */
	public record Parameters(double peak, double halfLifeH3n2Years, double halfLifeH1n1Years, double halfLifeBvicYears,
							 double driftK, double h1n1Pair, double futureDrift, double heterosubtypicSymptoms,
							 ImmunityConfigGroup.Combinator combinator, double priorBMaxShare, double priorBRampAge,
							 double priorBYears) {

		public static Parameters defaults() {
			return new Parameters(0.90, 4.1, 6.4, 6.4, 0.4, 1.0, 0.4, 0.0, ImmunityConfigGroup.Combinator.min, 0.6, 25.0, 3.0);
		}

		public Parameters withPeak(double peak) {
			return new Parameters(peak, halfLifeH3n2Years, halfLifeH1n1Years, halfLifeBvicYears, driftK, h1n1Pair, futureDrift,
					heterosubtypicSymptoms, combinator, priorBMaxShare, priorBRampAge, priorBYears);
		}

		public Parameters withFutureDrift(double futureDrift) {
			return new Parameters(peak, halfLifeH3n2Years, halfLifeH1n1Years, halfLifeBvicYears, driftK, h1n1Pair, futureDrift,
					heterosubtypicSymptoms, combinator, priorBMaxShare, priorBRampAge, priorBYears);
		}

		public Parameters withDriftK(double driftK) {
			return new Parameters(peak, halfLifeH3n2Years, halfLifeH1n1Years, halfLifeBvicYears, driftK, h1n1Pair, futureDrift,
					heterosubtypicSymptoms, combinator, priorBMaxShare, priorBRampAge, priorBYears);
		}

		public Parameters withH1n1Pair(double h1n1Pair) {
			return new Parameters(peak, halfLifeH3n2Years, halfLifeH1n1Years, halfLifeBvicYears, driftK, h1n1Pair, futureDrift,
					heterosubtypicSymptoms, combinator, priorBMaxShare, priorBRampAge, priorBYears);
		}

		public Parameters withHeterosubtypicSymptoms(double heterosubtypicSymptoms) {
			return new Parameters(peak, halfLifeH3n2Years, halfLifeH1n1Years, halfLifeBvicYears, driftK, h1n1Pair, futureDrift,
					heterosubtypicSymptoms, combinator, priorBMaxShare, priorBRampAge, priorBYears);
		}

		public Parameters withCombinator(ImmunityConfigGroup.Combinator combinator) {
			return new Parameters(peak, halfLifeH3n2Years, halfLifeH1n1Years, halfLifeBvicYears, driftK, h1n1Pair, futureDrift,
					heterosubtypicSymptoms, combinator, priorBMaxShare, priorBRampAge, priorBYears);
		}

		/** All three half-lives multiplied by {@code factor}; the prior immunity of B (A39) keeps its three years. */
		public Parameters withHalfLifeScale(double factor) {
			return new Parameters(peak, halfLifeH3n2Years * factor, halfLifeH1n1Years * factor, halfLifeBvicYears * factor, driftK,
					h1n1Pair, futureDrift, heterosubtypicSymptoms, combinator, priorBMaxShare, priorBRampAge, priorBYears);
		}

		/** The share of the oldest agents who carry B/Victoria immunity at the start; 0 switches the prior immunity off. */
		public Parameters withPriorBMaxShare(double priorBMaxShare) {
			return new Parameters(peak, halfLifeH3n2Years, halfLifeH1n1Years, halfLifeBvicYears, driftK, h1n1Pair, futureDrift,
					heterosubtypicSymptoms, combinator, priorBMaxShare, priorBRampAge, priorBYears);
		}
	}

	private MultiSeasonImmunity() {
	}

	/** The days of the points of a curve: every 365 days from 0 until the first on or beyond the last of {@code days} days. */
	public static int[] curveDays(int days) {
		int years = Math.max(1, (int) Math.ceil(days / 365.0));
		int[] points = new int[years + 1];
		for (int i = 0; i <= years; i++)
			points[i] = 365 * i;
		return points;
	}

	/** {@link #configure(Config, Parameters, List, int)} for the strains and the days of the four seasons with data. */
	public static void configure(Config config, Parameters parameters) {
		configure(config, parameters, MultiSeasonStrains.all(), MultiSeasonHorizon.KNOWN.days());
	}

	/**
	 * Adds the {@code immunity} group with the explicit model, the combinator, no protection against other pathogens, and a
	 * source for each strain with a curve for every target strain and every supported target status.
	 *
	 * @param strains the strains of the run in the order of their seasons ({@link MultiSeasonHorizon#strains()})
	 * @param days    the number of days of the run; the curves reach that far
	 */
	public static void configure(Config config, Parameters parameters, List<StrainSpec> strains, int days) {

		ImmunityConfigGroup immunity = ConfigUtils.addOrGetModule(config, ImmunityConfigGroup.class);
		immunity.setModel(ImmunityConfigGroup.Model.explicit);
		immunity.setCombinator(parameters.combinator());
		immunity.setOtherPathogensProtection(0.0);

		List<VirusStrain> order = strains.stream().map(StrainSpec::strain).toList();
		int[] curveDays = curveDays(days);
		for (VirusStrain source : order) {
			ImmunityConfigGroup.SourceParams params = immunity.getOrAddSource(source);
			for (VirusStrain target : order)
				for (DiseaseStatus status : ImmunityConfigGroup.SUPPORTED_TARGETS)
					params.setProtection(status, target, curve(source, target, status, parameters, order, curveDays));
		}

		if (parameters.priorBMaxShare() > 0.0)
			configurePriorB(config, immunity, parameters, order, curveDays);
	}

	/**
	 * The immunity to B/Victoria that the population carries at the start (D17): a product with a curve against {@code BVic}, a
	 * neutral entry of that product in the vaccination group, and the {@code priorImmunity} group that says who gets it.
	 *
	 * <p>The entry in the vaccination group is needed because the infection model reads the infectivity of every vaccinated
	 * infector, and a strain without an entry falls back to the SARS-CoV-2 values: it is set to 1.0 for every strain.</p>
	 */
	private static void configurePriorB(Config config, ImmunityConfigGroup immunity, Parameters parameters, List<VirusStrain> order,
										int[] curveDays) {

		ImmunityConfigGroup.SourceParams product = immunity.getOrAddSource(PRIOR_B);
		for (VirusStrain target : order)
			for (DiseaseStatus status : ImmunityConfigGroup.SUPPORTED_TARGETS)
				product.setProtection(status, target, priorBCurve(target, status, parameters, curveDays));

		VirusStrain[] strains = order.toArray(VirusStrain[]::new);
		VaccinationConfigGroup.VaccinationParams neutral = ConfigUtils.addOrGetModule(config, VaccinationConfigGroup.class)
				.getOrAddParams(PRIOR_B);
		neutral.setInfectivity(VaccinationConfigGroup.forStrain(strains).atDay(0, 1.0));
		neutral.setBoostInfectivity(VaccinationConfigGroup.forStrain(strains).atDay(0, 1.0));

		PriorImmunityConfigGroup who = ConfigUtils.addOrGetModule(config, PriorImmunityConfigGroup.class);
		who.setProduct(PRIOR_B);
		who.setShareByAge(Map.of(0, 0.0, (int) Math.round(parameters.priorBRampAge()), parameters.priorBMaxShare()));
	}

	/**
	 * The curve of the product of the earlier B/Victoria exposure: against B/Victoria, infection and symptoms, what an infection
	 * {@code priorBYears} before the start has left (peak times the decay over those years), decaying on with the half-life of B;
	 * against everything else, nothing.
	 */
	static ProtectionCurve priorBCurve(VirusStrain target, DiseaseStatus status, Parameters parameters, int[] curveDays) {

		if (!target.equals(MultiSeasonStrains.BVIC) || !PROTECTED.contains(status))
			return ProtectionCurve.NONE;

		double halfLifeDays = parameters.halfLifeBvicYears() * 365.0;
		double atStart = parameters.peak() * Math.pow(0.5, parameters.priorBYears() * 365.0 / halfLifeDays);
		double[] points = new double[curveDays.length * 2];
		for (int i = 0; i < curveDays.length; i++) {
			points[2 * i] = curveDays[i];
			points[2 * i + 1] = Math.round(atStart * Math.pow(0.5, curveDays[i] / halfLifeDays) * 10_000) / 10_000.0;
		}
		return ProtectionCurve.of(points);
	}

	/**
	 * The curve of the protection against {@code status} of a strain {@code target} that an infection with {@code source} gives,
	 * among the strains of the four seasons with data.
	 */
	public static ProtectionCurve curve(VirusStrain source, VirusStrain target, DiseaseStatus status, Parameters parameters) {
		return curve(source, target, status, parameters, MultiSeasonStrains.all().stream().map(StrainSpec::strain).toList(),
				CURVE_DAYS);
	}

	/** As {@link #curve(VirusStrain, VirusStrain, DiseaseStatus, Parameters)} among the strains {@code order} of a run. */
	public static ProtectionCurve curve(VirusStrain source, VirusStrain target, DiseaseStatus status, Parameters parameters,
										List<VirusStrain> order, int[] curveDays) {

		double relation = relation(source, target, status, parameters, order);
		if (relation == 0.0)
			return ProtectionCurve.NONE;

		double halfLifeDays = halfLifeYears(MultiSeasonStrains.lineage(source), parameters) * 365.0;
		double[] points = new double[curveDays.length * 2];
		for (int i = 0; i < curveDays.length; i++) {
			double protection = relation * parameters.peak() * Math.pow(0.5, curveDays[i] / halfLifeDays);
			points[2 * i] = curveDays[i];
			points[2 * i + 1] = Math.round(protection * 10_000) / 10_000.0;
		}
		return ProtectionCurve.of(points);
	}

	/**
	 * The relation {@code r} of two strains for a target status: 1 for a strain with itself; within a lineage the product of the
	 * steps between the two strains in {@code order}: {@code driftK} between the two A(H3N2) strains of the seasons with data
	 * (A5), {@code h1n1Pair} between the two A(H1N1)pdm09 strains (A3), {@code futureDrift} for a step to or from a strain of a
	 * season after 2025/26; the heterosubtypic value between A(H3N2) and A(H1N1)pdm09 for showing symptoms only (D2, A4), 0
	 * against infection between subtypes, 0 between influenza A and B (A13), and 0 against every status beyond showing
	 * symptoms (A14).
	 *
	 * @param order the strains of the run in the order of their seasons
	 */
	static double relation(VirusStrain source, VirusStrain target, DiseaseStatus status, Parameters parameters,
						   List<VirusStrain> order) {

		if (!PROTECTED.contains(status))
			return 0.0;
		if (source.equals(target))
			return 1.0;

		MultiSeasonStrains.Lineage from = MultiSeasonStrains.lineage(source);
		MultiSeasonStrains.Lineage to = MultiSeasonStrains.lineage(target);

		if (from == to) {
			List<VirusStrain> chain = order.stream().filter(s -> MultiSeasonStrains.lineage(s) == from).toList();
			int a = chain.indexOf(source), b = chain.indexOf(target);
			if (a < 0 || b < 0)
				throw new IllegalArgumentException("Strains " + source + " and " + target + " have to be among " + order);
			double relation = 1.0;
			for (int i = Math.min(a, b); i < Math.max(a, b); i++)
				relation *= step(chain.get(i), chain.get(i + 1), from, parameters);
			return relation;
		}
		if (from == MultiSeasonStrains.Lineage.BVIC || to == MultiSeasonStrains.Lineage.BVIC)
			return 0.0;

		// A(H3N2) and A(H1N1)pdm09
		return status == DiseaseStatus.showingSymptoms ? parameters.heterosubtypicSymptoms() : 0.0;
	}

	/** The relation of two neighbouring strains of a lineage. */
	private static double step(VirusStrain earlier, VirusStrain later, MultiSeasonStrains.Lineage lineage, Parameters parameters) {
		if (!MultiSeasonStrains.known(earlier) || !MultiSeasonStrains.known(later))
			return parameters.futureDrift();
		return switch (lineage) {
			case H3N2 -> parameters.driftK();
			case H1N1PDM09 -> parameters.h1n1Pair();
			case BVIC -> throw new IllegalStateException("The seasons with data have one B/Victoria strain");
		};
	}

	private static double halfLifeYears(MultiSeasonStrains.Lineage lineage, Parameters parameters) {
		return switch (lineage) {
			case H3N2 -> parameters.halfLifeH3n2Years();
			case H1N1PDM09 -> parameters.halfLifeH1n1Years();
			case BVIC -> parameters.halfLifeBvicYears();
		};
	}
}
