# Influenza: multi-season scenario (2022/23 to 2025/26)

Working document of the branch `js/Influenza-multiseasonal`. Influenza only; RSV is out of scope.
This is a **decision and assumption log**, not an implementation plan. Every assumption is recorded when it is
made, with its confidence and what would refute it.

Related: `Scenarios/Cologne/README.md` (the base scenario), `InfluenzaParameterisation` and `GenerateInfluenzaConfig`
(its generator), `influenza-parameterisation.md` (parameter sources; written for 2022/23, partly superseded),
`../../docs/multi-pathogen-immunity-change-list.md` (immunity model). The implementation steps are in
`influenza-multiseasonal-change-list.md`.

Confidence: **H** high, **M** medium, **L** low, **NE** no evidence found (explicit assumption).

---

## 1. Scope and base scenario

### 1.1. The base scenario (verified in `Scenarios/Cologne` and the generator)

The multi-season scenario extends the existing Cologne influenza scenario, which covers a single season, 2025/26:

- **Period:** Monday of KW39/2025 (2025-09-22) to Sunday of KW20/2026 (2026-05-17), one week before the RKI season
  (KW40 to KW20) up to its end. Senozon Cologne population, 25 % sample, ordinary activity pattern.
- **No COVID-era inputs:** no pandemic mobility reductions, no masks, no tracing, no COVID household-susceptibility
  calibration. The only policy is **school closures in the NRW school holidays** (schools at 20 %, kindergartens and
  universities stay open), currently for 2025/26.
- **Import** follows the weekly laboratory-confirmed notifications of NRW (RKI IfSG open data, centred three-week
  mean, fractional agents carried from day to day); only the level (0.0025 agents per day per weekly case) is free.
- **Weather:** the generator sets `leisureOutdoorFraction` to a fixed pattern for 2025/26. Weather CSVs (Open-Meteo,
  ERA5) for 2025/26 and a 1996 to 2025 average are in the folder, with a helper `weatherOutdoorFraction`, which the
  generator does not use yet.
- **Observed data for checks:** NRW notifications and ICOSARI SARI (national), both 2025/26.

### 1.2. Horizon: four seasons, 2022/23 to 2025/26 (D6)

The run starts in **2022/23** and ends with the season the base scenario already covers, 2025/26.

- 2022/23 is the season with the **least recent immunity** (influenza barely circulated in 2020 to 2022), so a start
  without immunity is defensible there (A1). An earlier draft started in 2023/24 and needed the population to carry
  immunity it could not represent; shifting the start one year back replaces that.
- 2022/23 is the only season with COVID-era measures. **Masks are kept for it** (section 1.3); mobility reductions and
  the other COVID inputs are not.

### 1.3. Masks in 2022/23 (D6)

- Base run: masks as in the COVID Cologne scenario, **45 % cloth and 45 % surgical** in `pt`, `errands`, `shop_daily`
  and `shop_other`, from the start of the run until **2023-01-31**, and none afterwards.
- The end date is the NRW rule: the mask requirement in local public transport ended on 1 February 2023, in long-distance
  transport on 2 February 2023 (NRW press release on the changes of 1 February 2023).
- For `errands` and the shops no mandate of autumn 2022 was found or checked; the COVID scenario carries those shares,
  and they are probably too high there (A28). Sensitivity cases: masks in `pt` only, and no masks.
- Masks act only on the respiratory route (shedding and intake factors); the contact route is not affected.

---

## 2. Strains by season

### 2.1. What circulated (Germany)

| Season | Dominant variant | Sequenced / typed | Notes | Source |
|---|---|---|---|---|
| 2022/23 | A(H3N2), 3C.2a1b.2a.2b | sentinel KW40 to KW44/2022: 95 H3N2, 1 H1N1pdm09, 2 B/Victoria | Early wave: RKI start KW43, peak KW50, ended KW1/2023. A B/Victoria wave followed in January to March 2023 | ARE-Wochenbericht KW44/2022 (doi:10.25646/10757) and later reports |
| 2023/24 | A(H1N1)pdm09 (clade A/Sydney/5/2021) | 719 H1N1 / 47 H3N2 / 146 B/Vic (n = 912) | Early, strong H1N1 wave, then B/Victoria (B exceeds H1N1 from KW10/2024) | RKI NRZ Influenza, "Virologische Analysen 2023/24" |
| 2024/25 | **Parallel** A(H1N1)pdm09 and B/Victoria, weak H3N2 | 313 H1N1 / 49 H3N2 / 385 B/Vic (n = 747) | Second-strongest season after 2017/18 | RKI NRZ Influenza, "Virologische Analysen 2024/25" |
| 2025/26 | A(H3N2), subclade K (2a.3a.1) | 558 H3N2 (534 subclade K) / 229 H1N1 / 2 B/Vic (n = 789) | Subclade K reacts 4 to 5 log2 steps lower with the reference serum than the vaccine virus | RKI NRZ Influenza, "Virologische Analysen 2025/26" |

Clade names and sequence counts for 2023/24 to 2025/26 come from the RKI web pages as summarised, not from the primary
reports; shares of sequenced samples are not shares of cases. Wave timing in section 4.2 comes from the primary weekly
reports.

### 2.2. Decided: which `VirusStrain`s

One `Pathogen("influenza")`. A strain is an **antigenic cluster within a season**, not a subtype in general, because
cross-protection depends on antigenic distance.

| Strain (config name) | Season | Subtype / lineage | Role in the model |
|---|---|---|---|
| `H3N2_2022_23` | 2022/23 | A(H3N2) 3C.2a1b.2a.2b | First strain; no prior immunity (A1) |
| `H1N1pdm09_2023_24` | 2023/24 | A(H1N1)pdm09 | Subtype switch: no cross-protection from H3N2 in the base run (D2) |
| `H1N1pdm09_2024_25` | 2024/25 | A(H1N1)pdm09 | Same subtype as 2023/24: high cross-protection (A3) |
| `BVic` | 2022/23 to 2024/25 | B/Victoria | **One strain for all three seasons** (D9): B immunity carries forward. Different lineage: no cross-protection from A strains (A13) |
| `H3N2K_2025_26` | 2025/26 | A(H3N2) subclade K | Same subtype as 2022/23 but strong drift: partial, low cross-protection (A5) |

Names contain no `/` or spaces, because they are written into snapshots, event files and config attributes.

**Why B is a strain of its own (D1, D9).** B/Victoria circulates next to the A strain in 2022/23 (a wave in January to March 2023), in 2023/24 (about 10 % of sentinel detections, late) and in 2024/25 (313 H1N1 vs 385 B by sequencing). One pooled strain per season would merge them although B/Victoria has a different age profile (Sauter 2026) and no cross-protection with the A strains. Being one strain over the three seasons, B carries its immunity forward. Whether the lineage stayed one antigenic cluster is assumed (A23).

**What a season's strains stand for.** Their import follows **all** influenza notifications of the season, split between the modelled strains (section 4.3). Influenza that has no strain of its own (H3N2 in 2023/24 and 2024/25, H1N1 in 2025/26, B in 2025/26) is counted as cases of the modelled strains (A30).

### 2.3. What is set at strain level and what at pathogen level

- **Pathogen** (`influenza`, shared by all strains): natural history, severity by age, isolation at symptom onset,
  respiratory route. Assumption A6: identical for all strains.
- **Strain** (`StrainParams`): `infectiousness` (to be calibrated per season), `ageSusceptibility`, `ageInfectivity`,
  `factorSeriouslySick` / `factorCritical`, import map. Since D13 `infectiousness` is the same for all strains, so the strains differ by age susceptibility (section 2.4), immunity and import.
- **Calibration (D13):** every strain has `infectiousness = 0.30`, the value that already gave a fairly good fit for 2025/26
  in the single-season scenario (reported by the project owner from runs with `--infectiousness`; not re-checked here;
  `config.xml` still holds the placeholder 1.0). The run is calibrated through **one common factor γ** on the
  `calibrationParameter`, the old common calibration coefficient (A33).
- **Immunity**: protection curves "target x source strain" (`ImmunityConfigGroup`) for each pair of strains; with five
  strains up to 25 pairs, set by rule (section 3), not typed by hand.

### 2.4. Age susceptibility per strain (D12)

Source: Sauter et al. 2026, Nature Communications 17, 9238 (doi:10.1038/s41467-026-76037-x); household cohort in South Africa
(rural and urban), 2016 to 2018, 327 households; hazard ratios of infection acquisition **relative to age 40 and over**,
adjusted for the pre-season HAI titre, the household and community force of infection, sex, HIV status and household size.
The values below were read in the open-access full text (PMC13526887) as summarised; the paper itself should be checked.

| Age | A(H3N2) | A(H1N1)pdm09 | B/Victoria |
|---|---|---|---|
| under 5 | not significantly raised | **2.69** (1.33 to 5.46) | **5.65** (2.85 to 11.21) |
| 5 to 11 | not significantly raised | not significantly raised | **5.66** (2.98 to 10.73) |
| 12 to 18 | **2.04** (1.19 to 3.49) | not significantly raised | **2.17** (1.07 to 4.42) |
| 19 to 40 | not reported separately | not reported separately | not reported separately |
| 40 and over | 1.0 (reference) | 1.0 (reference) | 1.0 (reference) |

Maps for `setAgeSusceptibility` (linear between the keys, as for the pooled strain so far; "not significantly raised" and
"not reported" are set to 1.0, A35):

| Strains | Map (age: value) |
|---|---|
| `H3N2_2022_23`, `H3N2K_2025_26` | 0: 1.0, 11: 1.0, 12: 2.04, 18: 2.04, 19: 1.0 (the map of the pooled strain, unchanged) |
| `H1N1pdm09_2023_24`, `H1N1pdm09_2024_25` | 0: 2.69, 4: 2.69, 5: 1.0 |
| `BVic` | 0: 5.65, 4: 5.65, 5: 5.66, 11: 5.66, 12: 2.17, 18: 2.17, 19: 1.0 |

The age effect of infectivity is not reported in the paper (only the duration of shedding, which the progression cannot
express by age); `ageInfectivity` stays without age effect.

**Normalisation (D16).** The hazard ratios are relative to adults *within* a subtype. With the adults at 1.0 in every strain, the
mean susceptibility over the ages of the population differs: 1.059 for A(H3N2), 1.068 for A(H1N1)pdm09 and **1.518 for B/Victoria**,
because the 5.65 under 12 years weighs in the contact-intense ages. Trial run 1 showed the consequence (section 12.1). The tables are
therefore scaled by a factor per strain so that each mean equals that of the A(H3N2) table: factor 1 for A(H3N2), **0.992** for
A(H1N1)pdm09 and **0.698** for B/Victoria, applied to every age, rounded to four decimals. The ages of the population are in
`Scenarios/Cologne-multiseason/population-ages.tsv` (588,124 agents of the sample, taken from the persons file of a run).

| Strains | Map (age: value) after the normalisation |
|---|---|
| `H3N2_2022_23`, `H3N2K_2025_26` | 0: 1.0, 11: 1.0, 12: 2.04, 18: 2.04, 19: 1.0 |
| `H1N1pdm09_2023_24`, `H1N1pdm09_2024_25` | 0: 2.6665, 4: 2.6665, 5: 0.9913 |
| `BVic` | 0: 3.9405, 4: 3.9405, 5: 3.9474, 11: 3.9474, 12: 1.5134, 18: 1.5134, 19: 0.6974 |

---

## 3. Cross-protection between strains

Status: **proposal, all numbers are placeholders** unless a source is given.

### 3.1. How the configuration expresses it

`ImmunityConfigGroup` (`model = explicit`) holds, for every source strain (`sourceKind = infection`) and every target
strain, one `protection` set per target status (`against`), each with a `ProtectionCurve` of protection over the days
since the source infection, e.g. `0>0.90|365>0.76|1460>0.46`.

- `against = infectedButNotContagious` is protection against **infection** (susceptibility).
- `against = showingSymptoms` (and `seriouslySick`, `critical`) multiplies the conditional probability of progressing to
  that status **given infection** by the remaining risk `1 - protection` (`DefaultDiseaseStatusTransitionModel`).
- The x-axis is days since the source infection, per episode. One curve carries both waning and the antigenic relation of
  the two strains; they cannot be separated inside a curve.
- Several past events are combined by `combinator`: `min` of the remaining risk (the best single protection wins) or the
  product.
- Every circulating target strain needs a curve for every supported status, for every source; "no protection" is written
  `0>0.0`. The curves are therefore **generated by a rule** and the config produced from it.

### 3.2. The rule

```
protection(S -> T, status, day) = r(S, T, status) * H_subtype(S)(day)
```

- `H(day)` is the **same-subtype** protection curve after natural infection: peak `P0`, then exponential waning with the
  half-life of the source subtype. It stands for protection against a *typically drifted* strain of the same subtype,
  because the half-life source measured protection against the strains circulating at the time, drift included (A10).
- `r(S, T, status)` is the relation factor in [0, 1].

| Parameter | Value | Range for sensitivity | Source |
|---|---|---|---|
| `P0` peak protection against infection | 0.90 | 0.7 to 0.95 | none (NE); same-season reinfection with the same strain stays small. PHIRST saw 17 % repeat infections within a season, mostly other subtypes |
| half-life, A(H3N2) | 4.1 years (adults), 3.5 (children) | 3.5 to 4.1 | Ranjeva 2019, Hong Kong 2009-2014, protection = 1 - P(infection \| exposure) |
| half-life, A(H1N1)pdm09 | 6.4 years (adults), 7.1 (children) | 6.4 to 7.1 | Ranjeva 2019 |
| half-life, B/Victoria | taken equal to H1N1pdm09, 6.4 years | 3.5 to 7.1 | none (NE) |

Age dependence is not used in the first version; adult values are taken.

Points (`P0 * 0.5^(day / half-life)`, rounded), days since infection 0 / 365 / 730 / 1095 / 1460:

| Subtype | 0 | 365 | 730 | 1095 | 1460 |
|---|---|---|---|---|---|
| A(H3N2), half-life 4.1 y | 0.90 | 0.76 | 0.64 | 0.54 | 0.46 |
| A(H1N1)pdm09 and B/Victoria, half-life 6.4 y | 0.90 | 0.81 | 0.72 | 0.65 | 0.58 |

### 3.3. The relation factors `r`

| Pair (source to target) | Status | `r` | Basis |
|---|---|---|---|
| `H1N1pdm09_2023_24` to `H1N1pdm09_2024_25` (same subtype, typical drift) | infection, symptoms | 1.0 | Vaccine strain A/Victoria/4897/2022 matched well in both seasons (RKI) |
| `H3N2_2022_23` to `H3N2K_2025_26` (same subtype, exceptional drift) | infection, symptoms | **0.4** (range 0.1 to 0.7) | Subclade K reacts 4 to 5 log2 steps lower than the vaccine virus (RKI 2025/26). No conversion from titre steps to protection was found (Q5) |
| A(H3N2) to A(H1N1)pdm09 and back, all pairs | infection | **0** | Hayward 2015: pre-existing NP-specific T cells did not protect against infection |
| A(H3N2) to A(H1N1)pdm09 and back, all pairs | symptoms | **0 in the base run (D2)**; sensitivity case 0.3 (range 0 to 0.7) | Hayward 2015: aOR 0.27 for symptomatic PCR-confirmed illness (upper bound). Perofsky 2024: subtype interference is a major driver of H3N2 epidemics (A4) |
| A to B/Victoria and back | infection, symptoms | 0 | No evidence found (A13) |
| any pair | `seriouslySick`, `critical` | 0 (`0>0.0`) | Protection against severity beyond the symptom step is not modelled (A14) |

Backward pairs (for example `H3N2K_2025_26` as source and `H1N1pdm09_2023_24` as target) never meet in a forward run, but
the config check requires them; they are filled by the same rule, using the same `r` as the forward pair.

In every season up to 2024/25 `BVic` co-circulates with the season's A strain. They do not protect each other, so a person can have both in one season, one after the other; simultaneous co-infection is not possible (one episode at a time). `BVic` protects against `BVic` by the B curve (same strain).

---

## 4. Import by season

Status: **proposal; the level is a calibration prior.**

### 4.1. How import works in the code (verified)

- Import is configured per strain as a dated map. The value on a day is the last entry on or before that day. **Before
  the first entry the default is 1 infection per day** (`RandomInitialInfections`: `findValidEntry(map, 1, date)`), and
  **after the last entry the last value persists**. The base generator already writes explicit daily zeros before the
  outbreak and a zero map for SARS-CoV-2; every strain needs the same, and an explicit `0` after the end of its window.
- The total number of imports is capped by `initialInfections`; the base scenario sets it to `Integer.MAX_VALUE` (the
  default of 10 would stop all import after ten infections).
- Each imported person is drawn uniformly at random from agents whose status is `susceptible` (no age or district
  filter). Agents in `recovered` are not candidates. **The protection curves are not consulted**: an agent with 0.76
  protection is chosen as readily as a naive one, and then infected (A19).
- The check of the immunity config counts a strain as circulating if any entry of its map is positive, so explicit zero
  entries do not change the check.
- `InfluenzaParameterisation.importSchedule` builds the map for **one** window from `SEASON_START` to `SEASON_END`
  (constants of 2025/26) and needs the weekly counts of the neighbouring weeks. It has to be generalised to several
  windows and strains.

### 4.2. Observed sentinel data (Germany)

Source: the weekly RKI ARE-Wochenbericht, table of the AGI practice sentinel at the NRZ for influenza viruses (18 primary
reports read, one per five weeks per season, 2022/23 to 2025/26). Weekly counts are in
[`influenza-sentinel-weekly.csv`](../Scenarios/Cologne-multiseason/influenza-sentinel-weekly.csv) in the scenario folder: samples, detections of A(H3N2), A(H1N1)pdm09
and B/Victoria, derived influenza positivity. Weeks not in the extracted tables are left out, not interpolated: 2024/25
KW45, KW50, KW3, KW8; 2025/26 KW45, KW50, KW3, and KW8 onward (not read). The KW40 rows of 2023/24, 2024/25 and 2025/26
are derived from the cumulative column of the same report. Weekly positivity is noisy around the turn of the year
(27 to 60 samples in KW52 and KW1).

| Season | RKI wave start | First week with positivity of 10 % or more | Peak week (positivity) | Subtype sequence |
|---|---|---|---|---|
| 2022/23 | KW43/2022, ended after 11 weeks with KW1/2023; peak KW50 | KW40 (12.1 %), the first reported week, so the season was already under way | KW50 (55.5 %) | A(H3N2) almost alone to KW2/2023; B/Victoria exceeds both A subtypes from KW3/2023 (80 B detections by KW7) |
| 2023/24 | KW50/2023 | KW50 (16.1 %); KW48 2.9 %, KW49 6.5 % | KW5/2024 (55.8 %) | A(H1N1)pdm09; B exceeds H1N1 from KW10/2024 (24 vs 23) |
| 2024/25 | KW1/2025 (lower confidence bound above 10 % in KW1 and KW2; KW52 has only 27 samples) | KW51 (19.0 %), KW50 missing; KW49 9.5 % | KW7/2025 (60.3 %) | A(H1N1)pdm09 and B in parallel; B exceeds both from KW6/2025 (73 vs 61) |
| 2025/26 | KW48/2025 | KW48 (17.6 %); KW47 9.8 % | KW5/2026 (64.8 %) | A(H3N2) subclade K; H3N2 above H1N1 from KW47; B negligible (2 detections) |

- Positivity rose from about 1 % to 10 % or more within 3 to 4 weeks: 2023/24 KW47 1.4 % to KW50 16.1 %; 2024/25 KW46
  0.6 % to KW51 19.0 %; 2025/26 KW44 1.2 % to KW48 17.6 %.
- 2024/25: the two waves rose in parallel. B lags H1N1 at take-off by one to two weeks (KW2: B 10, H1N1 35; KW4: B 70,
  H1N1 94), peaks later (B KW7 to KW9, H1N1 KW4) and declines more slowly (KW12: B 27, H1N1 12).
- Positivity is used for **timing and for the subtype split only**, never for level (A24): it depends on who is swabbed.

### 4.3. Proposal

1. **One import map per strain**, with explicit zeros before and after its window and through the summers (D3).
2. **Driver as in the base scenario**: weekly NRW IfSG notifications, centred three-week mean, the same constant
   (0.0025 agents per day per weekly case) in every season (A17). The series of all four seasons are pulled (section 4.4).
3. **Windows** as in the base scenario, Monday of KW39 to Sunday of KW20, for every strain: 2022-09-26 to 2023-05-21;
   2023-09-25 to 2024-05-19; 2024-09-23 to 2025-05-18; 2025-09-22 to 2026-05-17. Zero in the summer gaps.
4. **One modelled strain in a season (2025/26):** `H3N2K_2025_26` takes the whole driver (A30).
5. **Two modelled strains (2022/23, 2023/24, 2024/25):** the driver is split by the sentinel subtype share of each week
   between the A strain and `BVic`, normalised over the two (minor A subtypes are absorbed, A30). Shares are pooled over
   three weeks because the weekly counts are small. The sentinel table ends at KW7 (2022/23) and KW12 (2023/24 and
   2024/25); after that the last share is held (A31), and the weeks missing inside the table (2024/25 KW45, KW50, KW3,
   KW8) are filled by linear interpolation of the share. There is no lag parameter for B: its take-off and decline follow
   the share profile, and its own `infectiousness` decides whether the simulated wave keeps to it (Q9).
6. The previous season's strain gets import `0` (A7); it can still circulate from infections already in the population.

### 4.4. Data pulled (Q8)

The files are in `Scenarios/Cologne-multiseason/` (the single-season folder is unchanged). Where they overlap with the
files of `Scenarios/Cologne` they are **identical** (36 weeks of IfSG and of ICOSARI, 273 days of weather).

| File | Content | Source |
|---|---|---|
| `nrw-ifsg-influenza-2022-26.tsv` | weekly NRW notifications, 2022-W38 to 2026-W21, all 192 weeks | RKI IfSG, same file and commit as the base scenario |
| `germany-icosari-influenza-sari-2022-26.tsv` | weekly influenza SARI incidence, Germany, 00+, same weeks, complete | RKI ICOSARI, same file and commit as the base scenario |
| `cologne-weather-2022-26.csv` | daily `tmax` and `prcp`, 2022-09-01 to 2026-05-31, no gaps | Open-Meteo ERA5, same request as the existing 2025/26 file |
| `nrw-school-holidays-2022-26.tsv` | first and last day of autumn, Christmas, Easter, whit day and summer holidays, 19 entries | KMK "Ferien im Schuljahr" 2022/23 to 2025/26, row Nordrhein-Westfalen |

The KMK tables of 2022/23 and 2023/24 carry a "Stand" of January and September 2020, before the years they list; the NRW
dates of 2025/26 agree with `policy.conf`. The flexible holiday days of the schools are not in the file.

Season totals of the NRW notifications (KW39 to KW20) and the national ICOSARI influenza peak:

| Season | NRW notifications | Peak week (cases) | ICOSARI peak (per 100,000) |
|---|---|---|---|
| 2022/23 | 42,432 | 2022-W51 (7,636) | 13.6 in 2022-W50 |
| 2023/24 | 31,564 | 2024-W05 (4,557) | 14.6 in 2024-W06 |
| 2024/25 | 64,807 | 2025-W05 (9,037) | 15.2 in 2025-W05 |
| 2025/26 | 37,975 | 2026-W06 (4,085) | 15.1 in 2026-W06 |

The notifications vary by a factor of two between seasons while the ICOSARI peaks are nearly equal (13.6 to 15.2): the
notifications follow testing, not only disease. With the same import constant in every season (A17) the import follows
that variation (Q16).

### 4.5. Import level by season (Q16)

Status: **decided (D10): one constant in all seasons (option A); the level is varied as a sensitivity case.**

What the level does, from the data of section 4.4:

- The notifications grow by **0.62 to 0.67 per week** at take-off in all four seasons (steepest three-week span: 2022-W44 to
  W47, 2023-W48 to W51, 2024-W52 to 2025-W03, 2025-W47 to W50). Early in the wave the epidemic grows roughly like
  `exp(r t)` from its seed, so a factor of two in the import moves the take-off by `ln 2 / r`, **about 1.0 to 1.1 weeks**.
- The differences in timing between the seasons are far larger (peak notifications 2022-W51, 2024-W05, 2025-W05,
  2026-W06) and come from the **profile** of the import, from weather and holidays, not from the constant.
- The import total in agents per season with the base constant (0.0025 per weekly case, centred three-week mean, as written by
  `MultiSeasonImport`):

| Season | Import (agents) | Cases KW39 to KW44 (share of season) |
|---|---|---|
| 2022/23 | 742 | 865 (2.0 %) |
| 2023/24 | 552 | 170 (0.5 %) |
| 2024/25 | 1,134 | 229 (0.4 %) |
| 2025/26 | 664 | 365 (1.0 %) |

Options for the level:

| Option | Import per season | Comment |
|---|---|---|
| A. One constant (as the base scenario) | proportional to the notifications: 552 to 1,134, a factor of 2.05 | The 0.30 fit of 2025/26 used it. The notifications follow testing (notifications per unit of ICOSARI: 545, 348, 488, 280 in the four seasons) |
| B. Equal import total in every season | the shape of the notifications, rescaled to one total | Removes testing intensity, keeps the profile. Adds a level for the total |
| C. Scaled to the ICOSARI season sum (77.9, 90.8, 132.8, 135.7) | factor 1.74, and a different order than A: 2022/23 lowest, 2024/25 and 2025/26 highest | ICOSARI is national and lags the infections by days; a proxy of burden, not of introductions |

Reading: A and C disagree in rank (2022/23 has the second-highest import under A and the lowest under C), so neither is
better founded, and each B or C adds a per-season free level that trades off against the per-season `infectiousness`
(A17) and cannot be separated from it on one curve per season. A factor of 2 is worth about one week of take-off, which
the calibration of `infectiousness` and the start of the season partly absorb.

Decision (D10): **A**, with two checks: (1) the imported share of infections at the peak of each season in the run's
`diseaseImport.tsv` (the base scenario README asks for it); (2) a sensitivity case with the import level multiplied by 0.5
and by 2 (Q16). Result of the checks decides whether B or C is worth revisiting.

---

## 5. Refractory period of `recovered`

Status: **decided (D4): 7 days in the base run, 0 and 14 days as sensitivity cases.** The value itself is a placeholder
(A25).

### 5.1. What the state does in the code

- An agent in `recovered` is not infectious and **is not a candidate for infection at all** (`AbstractContactModel`), and
  imports draw only from `susceptible` agents. Protection curves are never consulted for it.
- The agent returns to `susceptible` through `recovered -> susceptible`. `InfluenzaParameterisation.progressionConfig`
  sets `fixed(365)`. Under the explicit immunity model the curves take over from that moment, **counted in days since the
  infection date**, not since recovery. While the gate is shut the curves do nothing, so a long period double-counts
  immunity (change list, section 2).
- The episode ends by the transitions into `recovered` already: the influenza transitions put the agent there when
  shedding has ended (asymptomatic after a median of 4 days of contagiousness, symptomatic after a median of 6 days of
  illness; hospital stays later). `recovered` does not have to cover infectiousness.

### 5.2. What a short period still has to represent

| Job | Evidence | Consequence |
|---|---|---|
| Protection against the **same strain** after the episode | Antibody titres peak within about 14 days after infection | Carried by the curve (`P0`, A11); no extra gate needed |
| Short-lived protection against **other strains**, for which the cross curves are zero (H1N1, B, H3N2) | Ferrets: interference only when the second infection came less than one week after the start of the first, with ongoing shedding of the first virus (Laurie 2015). Population data: a short refractory period after influenza lowers later virus infections (Nickbakhsh 2019) | The ferret window is counted from the **start** of the first infection, which in our clock has already passed when the agent leaves the episode. It does not justify a long gate; it supports at most about a week |
| Avoiding an infection on the day after recovery by a neighbour who is still shedding | Model property, no biology | A day or a few |

The evidence bounds the period from above (about one week) and gives no lower bound beyond a technical one. The number is
a modelling choice; its effect is on **sequential infections with another strain**, which matter only where two strains
co-circulate (2024/25: `H1N1pdm09_2024_25` and `BVic`).

### 5.3. Decision (D4)

- `recovered -> susceptible`: **`fixed(7)`** for influenza, all pathways into `recovered` alike.
- Sensitivity cases: 0 and 14 days (Q11).
- Must be switched **together with** the explicit immunity model (`immunity` module, `model = explicit`). With the legacy
  model a short period would remove immunity altogether.
- Consequence: within-season reinfection with the **same strain** becomes possible (residual risk `1 - P0` = 10 %, A11),
  which `fixed(365)` excludes. Results will differ from the current single-season scenario (A27).

---

## 6. Run layout (Q2)

Status: **decided (D5): one continuous timeline, the summer is simulated.** Snapshots are an operational aid only.

### 6.1. What the code allows (verified)

- The date of an iteration is `startDate + iteration - 1`. A run from a snapshot (`startFromSnapshot`) continues at the
  snapshot's iteration; `startDate` must stay the original one.
- A snapshot is a zip of the whole output directory plus the state of the handler, the reporting and the progression
  model (`EpisimRunner.writeSnapshot`). The **configuration is not taken from it**: the restarting run uses its own
  config, and the antibody configuration of the snapshot run is superseded. Changing import maps, policies, strain
  parameters or protection curves for the part after the snapshot is an intended use.
- `snapshotInterval` writes a snapshot at iterations that are multiples of the interval. The snapshot binary format
  carries no version marker; a snapshot must be read by the build that wrote it. `RunEpisimSnapshotTest` has
  `compareSnapshots`, and `fixedSnapshot` is disabled (file too large for git); whether they pass was not checked.

### 6.2. Decision and consequences

The run starts on **2022-09-26** (Monday of KW39/2022) and ends on **2026-05-17** (Sunday of KW20/2026): **1,330
iterations**, not cut at the season borders. Import is zero between the windows (D3). Immunity needs no special handling
in the summer: the curves count days since infection.

| Season window | Dates | Iterations |
|---|---|---|
| 2022/23 | 2022-09-26 to 2023-05-21 | 1 to 238 |
| summer | 2023-05-22 to 2023-09-24 | 239 to 364 |
| 2023/24 | 2023-09-25 to 2024-05-19 | 365 to 602 |
| summer | 2024-05-20 to 2024-09-22 | 603 to 728 |
| 2024/25 | 2024-09-23 to 2025-05-18 | 729 to 966 |
| summer | 2025-05-19 to 2025-09-21 | 967 to 1,092 |
| 2025/26 | 2025-09-22 to 2026-05-17 | 1,093 to 1,330 |

A single season took about nine minutes per 100 iterations in the earlier test; the cost of 1,330 iterations was not
measured, and a summer with few infected agents may be cheaper per iteration.

**Inputs for the whole timeline (D7, D8):** weather and school holidays are taken from data for the **whole period**
(2022-09-26 to 2026-05-17, summers included):

- `leisureOutdoorFraction` from daily weather of Cologne (Open-Meteo, the source of the existing 2025/26 file) through the
  helper `weatherOutdoorFraction`, with the 1996 to 2025 average file as it exists;
- school closures from the KMK tables of the NRW school holidays for every year of the horizon: autumn, Christmas,
  Easter and summer holidays 2022/23 to 2025/26 (`policy.conf` has 2025/26 only);
- masks for 2022/23 (section 1.3).

Weekly movement patterns are the same weekday, Saturday and Sunday event files repeated, so mobility does not change by
year; only school holidays, outdoor fraction and the masks of 2022/23 do.

### 6.3. Snapshots between seasons

With `snapshotInterval = 100` (thirteen snapshots over 1,330 iterations), three fall in the summer gaps:

| Snapshot | Date | Next import window |
|---|---|---|
| iteration 300 | 2023-07-22 | 2023/24, from 2023-09-25 (iteration 365) |
| iteration 700 | 2024-08-25 | 2024/25, from 2024-09-23 (iteration 729) |
| iteration 1000 | 2025-06-21 | 2025/26, from 2025-09-22 (iteration 1,093) |

A run restarted from a snapshot saves the earlier seasons for sensitivity cases, **only where the changed parameter cannot
act before the snapshot**:

| Sensitivity case | Acts from | Restart from |
|---|---|---|
| heterosubtypic protection against symptoms, `r` = 0.3 (D2) | H3N2 history meets H1N1: 2023/24 | iteration 300 |
| cross-protection within the H1N1 pair (A3) | 2024/25 | iteration 700 |
| drift factor `r` for subclade K (A5) | 2025/26 | iteration 1000 |
| refractory period 0 and 14 days (D4), masks variants (A28) | from the start | **full run** |

A restarted case is comparable with the base run only if the random stream continues the same way (`snapshotSeed =
restore`, the default). Each snapshot contains a copy of the whole output directory, so `writeEvents` should be limited
to what the analysis needs.

### 6.4. Rejected

- **Separate runs per season with `startFromImmunization`:** the history replay needs a previous run's events that are
  long enough (the code throws otherwise), gives no state of the infection episodes, and makes sense only if the summer
  is skipped, which D5 excludes.
- **Skipping the summer by a date jump:** the dates of infections and the curves are tied to the iteration count.

---

## 7. Vaccination (Q3)

Status: **decided (D19, 2026-10-13): vaccination of persons aged 60 and over is part of the base run (V1), with the local coverage of Köln and Berlin (sections 7.5, 7.6).** Sections 7.1 to 7.4 are the earlier analysis (D11, no vaccination in the first stage), kept as the record of the options; D11, A2 and A34 are superseded by D19 and A41 to A48.

### 7.1. Data found

Coverage of the seasonal vaccination of persons aged 60 and over in Germany (RKI vaccination surveillance, claims data of
the statutory health insurance physicians):

| Season | Coverage, 60 and over | Notes |
|---|---|---|
| 2022/23 | 37 % | district range 10 % to 61 % |
| 2023/24 | 38.2 % | 80 and over 49.4 %, 70 to 79 43.2 %, 60 to 69 28.8 % |
| 2024/25 | 34 % | lowest since reporting began in 2008/09 |
| 2025/26 | not found | the RKI bulletin of 17 September 2026 was not read |

For other ages only one figure was found: children and adolescents with an underlying condition, about 10 % in 2024/25.
Coverage of persons under 60 without risk factors, the timing of the vaccinations within the season, and the split by
vaccine type were not found (the weekly timing is available from the RKI on request).

Vaccine effectiveness in Europe (VEBIS, test-negative studies; interim estimates for the later seasons):

| Season | A(H1N1)pdm09 | A(H3N2) | B |
|---|---|---|---|
| 2022/23 (primary care, all ages) | 46 % (35 to 56) | 36 % (25 to 45) | 76 % (70 to 81) |
| 2023/24 (interim, primary care / hospital) | 53 % (41 to 63) / 44 % (30 to 55) | 30 % (-3 to 54) / 14 % (-32 to 43) | not in the excerpt |
| 2024/25 (interim, all influenza A) | 32 to 53 % primary care, 33 to 56 % hospital | (within influenza A) | 58 % and more |
| 2025/26 | not found | not found (subclade K reacted 4 to 5 log2 steps lower with the vaccine serum) | not found |

The figures are from search summaries of the Eurosurveillance and VEBIS papers, not from the papers themselves. The decline
of effectiveness within a season and the effectiveness against severe outcomes by age were not searched (NE).

### 7.2. How much it matters

- **Spread:** only a minority is vaccinated. The share of the population with a vaccination is about the share of the age
  group times its coverage; with about 30 % of the population aged 60 and over (not checked against the Cologne sample)
  and 34 to 38 % coverage that is about 10 %, and with effectiveness of 14 to 56 % the susceptibility of the whole
  population falls by a few percent. The effect on the course of a wave is small.
- **Severe outcomes:** hospitalisations are concentrated in the old, where the coverage is highest, so the effect on
  hospital numbers is larger than on infections. In this model it acts only through the `seriouslySick` curve of a
  vaccine product, which has no data here (A14 sets protection against severity to zero for infection-induced immunity).
- **Immunity history:** an annual vaccination adds a vaccine source to the history of a large share of the elderly; in the
  explicit model it is combined with infections by `min` (A15).

### 7.3. What the code needs (verified)

- The built-in models (`VaccinationByAge`, `VaccinationFromData`, `RandomVaccination`) follow the COVID logic: a first dose
  for agents with status `no`, one booster for agents with status `yes`, oldest first, limited by a daily capacity.
  **Annual vaccination every season is not supported by them.** A custom `VaccinationModel` is needed that calls
  `vaccinate` once per person and season. The person's history is a list and the explicit immunity model reads all of
  its entries, so repeated vaccinations can be represented.
- A vaccine is a `VaccinationType` and needs an immunity source of kind `product` with a curve per target strain and
  status. Because the target strains are season-specific, one product per season is natural (`flu_2022_23` and so on).
- **Every product also needs a `VaccinationParams` entry in `VaccinationConfigGroup`:**
  `DefaultInfectionModel.getVaccinationInfectivity` reads it for every vaccinated infector, and `getParams` throws for an
  unconfigured type. Its infectivity curves default to the SARS-CoV-2 values for a strain without an entry, so the entry
  must set a neutral infectivity (1.0) for every influenza strain, or vaccinated infectors would shed less by a COVID
  curve.
- Agents recovered within the last 180 days and agents not in `susceptible` are not vaccinated by the built-in models; a
  custom model would set its own rule.

### 7.4. Options

| Option | Content | Work |
|---|---|---|
| V0 | No vaccination (A2) | none |
| V1 | Persons aged 60 and over only, coverage per season from section 7.1 by age band, one product per season with effectiveness by strain and a within-season decline (placeholder), effectiveness against symptoms and severe outcomes set from the same figures | custom model, four products, neutral `VaccinationParams`, curves in the `immunity` group |
| V2 | V1 plus risk groups and children (about 10 %), coverage for the other ages | as V1, plus data that were not found |

Decision (D11): **V0 for the base run, V1 as stage 2**, because the effect on spread is a few percent, the calibration targets
(notifications, ICOSARI incidence of all ages) are not age-resolved, and V1 needs a custom model and season-specific
products whose effectiveness is uncertain and partly unknown (2025/26). V1 is the better choice once hospital outcomes of
the elderly are a target. The design of V1 (A34) is recorded now so that the stage can be started without new research on
coverage.

### 7.5. Local coverage data (2026-10-13)

Source: RKI, "Inanspruchnahme von Routineimpfungen in Deutschland - Ergebnisse aus der KV-Impfsurveillance" (Rieck et al. 2025, Zenodo, doi:10.5281/zenodo.18197755), file `KVIS_Impfquoten_Erwachsene.tsv`, read in full for Köln and Berlin on 2026-10-13. Claims data of the statutory insurance physicians, so the statutory insured only (privately insured are not in it).

- **Unit:** the district (`SK Köln`, key 5315; `SK Berlin`, key 11000); Berlin is one district, so there is no split by Bezirk.
- **Seasons:** 2008/09 to 2024/25, **no 2025/26**. Impfstatus is always `1 Dosis`.
- **Groups for influenza:** `Personen ab 60 Jahren` (bands 60-69, 70-79, 80+ and the total, from 2008/09); `Personen mit Grunderkrankung` (persons aged 18 and over with an underlying condition; bands 18-29, 30-39, 40-49, 50-59, 60-69, 70-79, 80+ and the total, from 2014/15; for Köln the total of 2014/15 is missing); `Schwangere` (**national only**: the district is `NA`, so there is nothing for Köln or Berlin). Nothing for persons under 18.
- **Columns:** `Bevoelkerung_Gewicht` is the size of the stratum, `Impfquote` the coverage in percent.

Coverage of persons aged 60 and over, percent (the total is the line `Gesamt`):

| Season | Köln 60-69 | 70-79 | 80+ | Köln total | Berlin 60-69 | 70-79 | 80+ | Berlin total | Germany (7.1) |
|---|---|---|---|---|---|---|---|---|---|
| 2022/23 | 34.2 | 47.9 | 52.3 | 42.8 | 39.7 | 55.8 | 61.7 | 50.3 | 37 |
| 2023/24 | 32.9 | 46.4 | 52.3 | 41.6 | 37.3 | 53.9 | 61.4 | 48.5 | 38.2 |
| 2024/25 | 29.5 | 42.2 | 48.8 | 37.8 | 33.6 | 50.1 | 58.6 | 44.8 | 34 |

Reading:

- Both cities lie **above the national figure** in every season (Köln by 3.4 to 5.8, Berlin by 10.3 to 13.3 percentage points on the total), and Berlin lies 7 to 7.5 points above Köln. The 60-69 band of 2023/24 is 32.9 (Köln) and 37.3 (Berlin) against 28.8 nationally (7.1). The national figures of 7.1 are from press summaries and not checked against this file; the difference may partly be definition.
- Since the peak of 2020/21 (Köln 49.4, Berlin 58.6 on the total) the coverage falls every season; from 2022/23 to 2024/25 it falls by 5.0 (Köln) and 5.5 (Berlin) points on the total, and by 4.7 and 6.1 points in the 60-69 band.
- The coverage rises steeply with age: 80+ is 1.5 to 1.8 times the 60-69 band.

**The risk group below 60.** The coverage of `Personen mit Grunderkrankung` is a share **of the persons with a condition**, not of the age group. The stratum size gives the prevalence: prevalence of a band = `Bevoelkerung_Gewicht` of the risk stratum divided by the size of the age band. The size of the band is taken from the age table of the scenario (`population-ages.tsv`, agents of the sample), scaled by the ratio of the stratum size of the 60+ group to the number of agents aged 60 and over (the factor is 1.75 for Köln and 3.09 for Berlin; the statutory insured only are in the strata). Result for 2024/25 (coverage of the group with a condition; prevalence; coverage of the whole age band, percent):

| Band | Köln: risk coverage / prevalence / **band** | Berlin: risk coverage / prevalence / **band** |
|---|---|---|
| 18-29 | 6.5 / 0.12 / **0.8** | 8.8 / 0.11 / **1.0** |
| 30-39 | 10.4 / 0.20 / **2.0** | 13.7 / 0.18 / **2.4** |
| 40-49 | 13.7 / 0.25 / **3.5** | 17.6 / 0.26 / **4.6** |
| 50-59 | 19.5 / 0.37 / **7.1** | 24.3 / 0.34 / **8.2** |

The coverage of the whole band below 60 is 1 to 8 percent. Over the agents of the scenario (`population-ages.tsv`) that makes **about one fifth as many vaccinated persons aged 18 to 59 as aged 60 and over** (Köln 12,300 against 55,900; Berlin 28,900 against 141,300 agents, 2024/25), so V1a leaves out the smaller part of the vaccinated. The prevalence in the bands 60-69 to 80+ comes out at 0.61 to 0.79, which is plausible, but it rests on the scale factor (A43). Agents aged 60 and over are 24.4 percent (Köln) and 25.5 percent (Berlin) of the population of the scenario; 7.2 assumed about 30 percent.

### 7.6. Design of V1 (D19)

**Who and how many.**

- Persons aged **60 and over** (the STIKO standard recommendation), coverage by band 60-69, 70-79, 80+ of the district and the season, from the table of 7.5 (D19, A41). Every agent of the band has the same probability; between the bands the shares are interpolated linearly over one year (keys at 69/70 and 79/80), as `PriorImmunityConfigGroup` does.
- Persons under 60 are **not** vaccinated in the first version (V1a). The risk group of 18 to 59 is prepared in the data file (coverage of the whole band, table above) and can be switched on later (V1b, Q28, A43).
- 2022/23 to 2024/25 use the season of the data; **2025/26 holds the 2024/25 value** (A42).

**When.** Per season one campaign from 1 October to 31 December, with a placeholder profile: 50 percent of the vaccinations of the season by 31 October, 85 percent by 30 November, 100 percent by 31 December, uniform within each month (A44, Q27). A person is vaccinated once per season.

The model draws every day and keeps no state apart from the vaccination history of the person: an agent who is not yet vaccinated with the product of this season, whose target share by age is `c`, is vaccinated on day `d` with the probability `h(d) = c * w(d) / (1 - c * W(d-1))`, where `w` is the share of the campaign that falls on day `d` and `W(d-1)` the share before it. The share vaccinated at the end of the campaign is then `c` for every age, and a run from a snapshot needs nothing but the history that the snapshot already holds. The draw of an agent on a day is a hash of the seed of the run, the day and the text of the id of the agent, not a number of the random stream of the run: it does not depend on the order of the agents, a restart from a snapshot repeats it, and the vaccination does not shift the random numbers of the rest of the simulation (so the runs with and without vaccination differ by the vaccination only). A person in `seriouslySick` or `critical` is skipped (A48); every other disease status is vaccinated, because the protection acts on later infections only.

**What the vaccine does.** One product per season (`flu_2022_23`, `flu_2023_24`, `flu_2024_25`, `flu_2025_26`) in the `immunity` group, with a curve over the days since the vaccination against the strains of **that season** and none against the others (a vaccination of one season does not protect against the strains of the later ones; its curve is zero by day 365 anyway).

- **Effectiveness (VE) of the season and the strain**, percent, from the VEBIS values of 7.1 (primary care, all ages), and a placeholder where there is none:

| Product | A strain of the season | `BVic` | Basis |
|---|---|---|---|
| `flu_2022_23` | H3N2 0.36 | 0.76 | 7.1, 2022/23 |
| `flu_2023_24` | H1N1 0.53 | 0.58 | 7.1, 2023/24 (primary care); B: none in the excerpt, taken from 2024/25 |
| `flu_2024_25` | H1N1 0.43 (middle of 0.32 to 0.53) | 0.58 | 7.1, 2024/25; B 58 percent and more |
| `flu_2025_26` | H3N2K 0.12 | not modelled (no B import in 2025/26) | 0.30 (H3N2, interim 2023/24) times 0.4, the drift factor of A5; no VEBIS value found (A45) |

- **VE as protection against infection and symptoms (A46).** The test-negative studies measure the protection against a medically attended, laboratory-confirmed illness. In the model it acts as `VE = 1 - (1 - p_inf)(1 - p_sym)`, with `p_inf = k * VE` against infection (`infectedButNotContagious`) and `p_sym` against symptoms given infection (`showingSymptoms`): `p_sym = 1 - (1 - VE) / (1 - p_inf)`. **`k = 0.5`** in the base run (sensitivity 0 and 1; with `k = 0` the vaccine would not reduce transmission, with `k = 1` it would be fully sterilising).
- **Protection against severe outcomes (`seriouslySick`, `critical`) given symptoms: zero (A46).** The hospital VE of 7.1 (44 against 53 percent for H1N1 in 2023/24) is close to the VE against the medically attended illness, so the protection is already in `p_sym`; the further conditional protection is not set. Whether this holds for the 60+ group is Q29.
- **Time profile (A47):** zero on the day of the vaccination, the full VE from day 14, a linear decline to half of the VE on day 180, and zero on day 365 (`0>0.0|14>VE|180>0.5*VE|365>0.0`). A placeholder; the decline within the season was not searched (NE in 7.1).
- **Infectivity:** neutral. A vaccinated infector sheds as an unvaccinated one; each product gets a `VaccinationParams` entry with infectivity 1.0 for all five strains, as `priorB` (A40, A48).
- **Combination with infections:** by `min` of the remaining risk, as for infections (A15): a person with a vaccination and an infection has the better of the two protections, not their sum.

**Effect to expect** (the order of magnitude of 7.2, now with the local figures): at the end of a campaign about 38 to 43 percent (Köln) and 45 to 50 percent (Berlin) of the agents aged 60 and over carry the product of the season, and with VE of 0.4 to 0.5 (and the profile of the curve) about 15 to 25 percent of the agents aged 60 and over are protected. The reduction in the susceptibility of the whole population is a few percent; the reduction of symptomatic cases in the old is larger, because they are the vaccinated ones.

**Outputs and checks.** The vaccination columns of the output count `priorB` (A40); they must be separated from the seasonal products before they are read (change list, I9). Two checks belong to the first trial run: the share vaccinated by age at the end of each campaign equals the coverage of the table (the model draws it, so a difference is a bug), and the attack rate of vaccinated against unvaccinated persons by age shows the VE that the curve gives.

---

## 8. Decisions

| # | Decision | Date |
|---|---|---|
| D1 | 2024/25 is modelled with two strains, an A(H1N1)pdm09 strain and B/Victoria, not one pooled strain. The B strain is `BVic` for all seasons (D9). | 2026-09-30 |
| D2 | Heterosubtypic protection (H3N2 and H1N1) is **zero for all statuses in the base run**. Protection against showing symptoms (`r = 0.3`, range 0 to 0.7) is added later as a sensitivity case. | 2026-09-30 |
| D3 | Import is one dated map per strain with explicit `0` entries from the first simulated day, through the summers and after the end of its window. | 2026-09-30 |
| D4 | The refractory period `recovered -> susceptible` is `fixed(7)` days in the base run for influenza; 0 and 14 days are sensitivity cases. It is switched together with the explicit immunity model. | 2026-09-30 |
| D5 | The multi-season run is one continuous timeline; the summer is simulated. Snapshots only save earlier seasons for sensitivity cases where the changed parameter cannot act before the snapshot. | 2026-09-30 |
| D6 | The horizon is the four seasons 2022/23 to 2025/26 (2022-09-26 to 2026-05-17, 1,330 iterations) on the base Cologne scenario. **Masks are kept in 2022/23** (until 2023-01-31), no other COVID-era inputs. This replaces the intermediate horizon of 2023/24 to 2025/26. | 2026-09-30 |
| D7 | Weather (`leisureOutdoorFraction`) is taken from data for the whole period, not from a repeated pattern. | 2026-09-30 |
| D8 | School holidays are taken from data (KMK, NRW) for the whole period, summers included. | 2026-09-30 |
| D9 | B/Victoria is **one strain `BVic` for 2022/23, 2023/24 and 2024/25**, imported by the sentinel B share of each week; B immunity carries forward. Replaces `BVic` and the shortened import window of `H3N2_2022_23`. | 2026-09-30 |
| D10 | The import constant is **one value for all seasons**: **0.01** agents per day per weekly NRW case, four times the constant of the single-season scenario (option A of section 4.5; the factor 4 after trial run 6, section 12.5). Sensitivity cases: factor 0.5 and 2 on this value. Checks: the imported share at the peak of each season (about 3 % in trial run 6). | 2026-09-30, revised 2026-10-01 |
| D11 | Vaccination is **not modelled in the base run** (option V0). The design V1 (60 and over, one product per season, section 7.4) is postponed to a second stage and started when hospital outcomes of the elderly become a target. **Superseded by D19.** | 2026-09-30 |
| D12 | Age susceptibility per strain from Sauter 2026 (section 2.4): H3N2 as the pooled strain so far, A(H1N1)pdm09 raised under 5, B/Victoria raised under 19. | 2026-09-30 |
| D13 | **All strains have `infectiousness = 0.30`; the run is calibrated through one common factor γ** that multiplies the `calibrationParameter` (equivalently all strain infectiousness values, because both enter the infection probability as factors). γ is the grid parameter of the batch. | 2026-09-30 |
| D14 | The event-writing settings of the base scenario stay (`writeEvents = episim`, `writeEventsInterval = 50`). | 2026-09-30 |
| D15 | One generator class (`GenerateInfluenzaConfig`) with a scenario selector, in this branch; no second class. | 2026-09-30 |
| D16 | The age tables of Sauter (section 2.4) are **scaled so that every strain has the same mean susceptibility over the ages of the population**. The reference is the mean of the A(H3N2) table, so the two A(H3N2) strains keep their table and the 0.30 found for them stays valid; the A(H1N1)pdm09 tables are multiplied by 0.992 and the B/Victoria table by 0.698 in every age. The age pattern of each strain is kept. | 2026-10-01 |
| D17 | The population carries **immunity to B/Victoria on the first day** (Q26 option b): a share of the agents rising linearly from 0 at age 0 to **0.6 at age 25 and over** (a placeholder, A39) gets the product `priorB`, which protects against infection and symptoms of `BVic` by what an infection three years earlier has left (0.65 on the first day, then the half-life of B). Implemented as an entry in the vaccination history through `PriorImmunityModel`; there is no vaccination of the run (D11). | 2026-10-01 |
| D18 | The base of the multi-season scenarios (`MultiSeasonVariant.BASE`, Cologne and Berlin) takes the values found on Cologne in sections 12.9 to 12.11: factor **0.5** on the infectiousness of `BVic` (0.15), relation **0.5** of the two A(H1N1)pdm09 strains, all half-lives **halved** (H3N2 2.05, H1N1pdm09 and B 3.2 years). They are first guesses for Berlin and not checked there. | 2026-10-01 |
| D19 | **Vaccination is part of the base run of the multi-season scenarios (Cologne and Berlin): option V1a of section 7.6.** Persons aged 60 and over are vaccinated once per season with one product per season (`flu_2022_23` to `flu_2025_26`); the coverage by band 60-69, 70-79, 80+ is that of `SK Köln` and `SK Berlin` in the RKI KV-Impfsurveillance (section 7.5); the campaign runs from 1 October to 31 December; the effectiveness comes from the VEBIS values (7.1) as protection against infection and symptoms, none against severe outcomes beyond the symptom step, no effect on infectivity. 2025/26 holds the 2024/25 coverage. Persons under 60 are not vaccinated in the first version (V1b, Q28). Vaccination is on in the base (`MultiSeasonVariant`, vaccination on) and a switch turns it off for the comparison with the run without it; there is no compatibility with the earlier configs, snapshots or results, because no results have been published. Reason for starting stage 2 now: the local coverage data, the missing input of D11, exist; the decision is the project owner's. The single-season scenarios are unchanged (no coverage for 2025/26 in the data). **Confirmed by the project owner on 2026-10-13:** V1a only (60+), the front-loaded campaign profile of A44, `k = 0.5` (A46), and the 2024/25 coverage held for 2025/26 (A42). Not yet confirmed and used as written: A41, A43 (the band steps), A45, A47, A48. | 2026-10-13 |

---

## 9. Assumption log

| # | Assumption | Conf. | Support / what would refute it |
|---|---|---|---|
| A1 | At the start of 2022/23 there is no immunity to influenza in the population (initial antibodies 0.0). This is a **deliberate** assumption, not an estimate. | L | Rationale: influenza barely circulated in 2020 to 2022, so the population has less recent immunity than in a normal year. But adults carry immunity from earlier years, and there is vaccination. Consequence: `infectiousness` calibrated on a population without immunity is biased low, and the bias carries into later seasons. Refuted by: age-specific serology for autumn 2022. |
| A2 | **Superseded by D19 (2026-10-13), see A41 to A48.** Vaccination is not modelled in the base multi-season run (V0). | L | Coverage of 34 to 38 % in those aged 60 and over and effectiveness of 14 to 56 % give a small effect on spread but a larger one on severe outcomes of the old (section 7.2). Overstates susceptibility of the elderly. Stage 2 (A34). |
| A3 | Within a subtype without strong drift (H1N1pdm09 2023/24 to 2024/25), `r = 1`: the full same-subtype curve applies. | L-M | The H1N1 vaccine strain matched well in both seasons per RKI. |
| A4 | Between subtypes, protection against **infection** is zero, but protection against **showing symptoms given infection** may be partial. Base run (D2): both zero. Sensitivity case: `r = 0.3` for symptoms. | L | Hayward 2015: T cells protect against symptomatic disease, not infection. Perofsky 2024: subtype interference is a major driver of H3N2 epidemics. 0.3 is a placeholder within 0 to 0.7. |
| A5 | Within a subtype under strong drift (`H3N2_2022_23` to `H3N2K_2025_26`), `r = 0.4` (range 0.1 to 0.7) for infection and symptoms. | NE | Subclade K reacts 4 to 5 log2 steps lower (RKI 2025/26); Kucharski 2015. Antigenic distance is not necessarily cross-protection. The 4 to 5 steps are measured against the 2023 vaccine virus, not against the 2022/23 virus, so this is only a proxy. |
| A6 | Natural history (durations, severity by age, isolation) is the same for all strains. Only `ageSusceptibility` (D12) and, through immunity and import, the season differ; `infectiousness` and `ageInfectivity` are equal (D13). | L-M | Durations: no data by strain. Transmissibility of A(H1N1)pdm09, A(H3N2) and B is certainly not equal in reality. |
| A7 | Each seasonal strain enters the population **only through import** in its season's window; the previous strain's import is zero. | L | The immunity model requires an immunity source on every history event (it throws if a strain arrived otherwise). |
| A8 | The population is static: no births, deaths or ageing over four years. | L | For influenza the bias is moderate. Must be published with the results. |
| A9 | Calibration against ICOSARI (national) and NRW notifications is applied to Cologne. | L | No Cologne series exists. |
| A10 | The same-subtype curve `H(day)` uses the Ranjeva 2019 half-lives (H3N2 4.1 y, H1N1pdm09 6.4 y) and **already contains typical drift**. | L-M | Ranjeva tested sera against the strains circulating in 2009 to 2014, so the waning mixes true waning and drift. Hong Kong cohort, not Germany. |
| A11 | The peak `P0 = 0.90` is a placeholder. | NE | Ranjeva reports no peak as one number. Range 0.7 to 0.95 for sensitivity. |
| A12 | The B/Victoria half-life is taken equal to H1N1pdm09 (6.4 y). | NE | No influenza B value found. |
| A13 | Protection between influenza A and B/Victoria is zero, for all statuses. | NE | No evidence found in the sources used. |
| A14 | Protection against `seriouslySick` and `critical` (given symptoms) is zero, for homologous and cross pairs alike. | L | Conservative, because no per-status values exist. Likely understates protection against severe disease. |
| A15 | Several past infections are combined with `min` (best single protection), not the product. | L | `min` does not accumulate protection over repeated infections. Sensitivity run needed. |
| A16 | Heterosubtypic protection against symptoms is constant over the horizon (held after the last curve point). | NE | No time profile found for T-cell mediated protection. |
| A17 | The import constant (0.0025 agents per day per weekly NRW case) is **equal in all seasons**. | NE | A calibration prior in the base scenario. Import level and strain `infectiousness` trade off; fixing the import makes `infectiousness` absorb the difference. The notifications vary by a factor of two between seasons (31,564 to 64,807) while ICOSARI peaks are nearly equal (section 4.4), so the same constant makes the import follow testing. Q16. |
| A18 | Imported persons are drawn uniformly from susceptible agents, with no age or district structure. | L | Same as the base scenario. Real introductions are probably age-selective. |
| A19 | Imports **ignore protection** (property of `RandomInitialInfections`). | L | Import is small next to local incidence. The bias grows with the share of protected agents in later seasons. Q10. |
| A22 | Import stops at the end of each season's window, although in reality some introductions continue. | L | Negligible next to local incidence within the season. |
| A23 | `BVic` is **one antigenic cluster** over 2022/23 to 2024/25: an infection in one season protects against `BVic` in the next by the B curve, as against the same strain. Before 2022/23 the population carries the prior immunity of D17 (A39). | L | The lineage B/Victoria (clade V1A.3a.2 in 2022/23) stayed the only B lineage; in 2024/25 the reference serum reacted weaker with the B viruses than with the vaccine strain (RKI), so some drift is ignored. |
| A24 | Sentinel positivity and subtype shares are used for timing and for the subtype split only, never for level. | L | The share of swabs that is positive depends on who is swabbed and on sample numbers. |
| A25 | The refractory period `recovered -> susceptible` is `fixed(7)` days for influenza (D4); the value is a placeholder. | NE | Interference evidence bounds it above at about one week (Laurie 2015; Nickbakhsh 2019) and gives no lower bound. Sensitivity: 0 and 14 days. |
| A26 | After the refractory period, protection against the same strain is given by the curve from its **day 0 of infection** (`P0` already applies), without a ramp-up. | L | Titres peak within about 14 days, so the first days after recovery are slightly overstated; the agent leaves the episode after about 5 to 12 days. |
| A27 | Within-season reinfection with the same strain is possible (residual risk `1 - P0`). This changes results against the current single-season scenario with `fixed(365)`. | L | PHIRST saw 17 % repeat infections within a season, mostly other subtypes; same-strain reinfection is rare. `P0` is a placeholder (A11). |
| A28 | Masks in 2022/23: 45 % cloth and 45 % surgical in `pt`, `errands`, `shop_daily`, `shop_other` from the start to 2023-01-31, none afterwards; otherwise no COVID-era inputs in 2022 to 2026. | L | The end date is the NRW rule for public transport (1 February 2023). For `errands` and the shops no mandate of autumn 2022 was found or checked, so those shares are probably too high; the wearing share in `pt` is taken from the COVID scenario, not from observations. Sensitivity: `pt` only, none. |
| A29 | Summer transmission of an old strain dies out by itself under the seasonal outdoor fraction, so no old strain reappears in the next winter. | L | Not checked. If an old strain persists at a low level, it competes with the new strain in the next season. |
| A30 | The modelled strains of a season stand for **all influenza** of that season: import follows all notifications, so influenza without a strain of its own is counted as cases of the modelled strains. | L | Examples: minor A subtypes in 2023/24 and 2024/25 (H3N2 about 7 % of sequenced samples in 2024/25); in 2025/26 H1N1 (about 26 % of typed sentinel detections, not small) and B (2 detections). Those cases get the modelled strain's infectiousness and immunity. |
| A31 | The import split between the A strain and `BVic` uses sentinel shares pooled over three weeks; missing weeks inside the table (2024/25 KW45, KW50, KW3, KW8) are filled by linear interpolation of the share, and after the last week of the table (KW7/2023, KW12/2024, KW12/2025) the last share is held to KW20. | L | Weekly counts are small (0 to 173); pooling smooths but blurs the take-off. The held share in the tail is unchecked (the B share may rise further or fall). |
| A33 | All strains have `infectiousness = 0.30`, and the four seasons are calibrated together by **one factor γ**. | L | The 0.30 is the reported good fit of the single-season 2025/26 scenario (not re-checked here; `config.xml` holds 1.0). With equal infectiousness the sizes and timing of the seasons have to come from age susceptibility, immunity, import, weather and holidays, and one parameter is fitted to four seasons, so the fit will differ from season to season; that is also a result. The partial protection against K from 2022/23 (`r = 0.4`, A5) means γ for 2025/26 alone would not stay at 1. If one γ cannot reproduce the seasons, the fallback is a factor per season (a change of D13). |
| A34 | **Superseded by D19 and A41 to A48 (2026-10-13): the coverage is now the local one.** Stage 2 (V1): only persons aged 60 and over are vaccinated, with the national coverage of the season (37 %, 38.2 %, 34 %; 2025/26 to be found), split by age band where known (60 to 69, 70 to 79, 80 and over), one product per season, effectiveness by strain and season from the VEBIS estimates (section 7.1) with a placeholder decline over the season. | L | Coverage is from claims data of the statutory insurance physicians and is national, not Cologne. Effectiveness is test-negative data from primary care and hospitals, for all ages or older adults, and the interim values of 2023/24 and 2024/25 may change. No data for the timing inside the season, the decline of effectiveness, or the effectiveness against severe outcomes (NE). |
| A35 | In the age tables of section 2.4 "not significantly raised" and "not reported separately" are set to 1.0. | L | The paper gives no number for them; a non-significant hazard ratio above 1 is possible (the confidence intervals are wide). The cohort is South African, 2016 to 2018, with HIV-related adjustment, and the estimates are adjusted for the HAI titre, which this model does not have; the age effect may partly include immunity that the model treats separately. |
| A36 | The outdoor fraction of the leisure contacts comes from the weather (D7) with the parameters of the VSP production scenarios (middle temperature 18.5 C, range 5 C, rain threshold 0.5 mm). In the window of 2025/26 it is **much lower than the fixed pattern** of the single-season scenario: mean 0.10 against 0.35; monthly means weather against pattern: October 0.08 against 0.44, November 0.05 against 0.14, December and January 0.00 against 0.10, March 0.13 against 0.44, April 0.27 against 0.76, May 0.26 against 0.80. | L | Less transmission is blocked by outdoor contacts in autumn and spring, so a wave grows faster in the same population, and the common factor γ for the same wave is lower than under the pattern. The 0.30 fit of the single-season scenario (A33) was made with the pattern and has to be checked again. The mapping from temperature to outdoor share itself is a COVID-era assumption (the choice of 18.5 C and 5 C, and the rain threshold). |
| A37 | The hazard ratios of Sauter 2026 are used as the **pattern across the ages** of each strain, scaled to the same mean susceptibility over the population (D16). The mean itself (the level) is that of the A(H3N2) table. | L | Trial run 1, before the normalisation: mean susceptibility 1.06 (H3N2), 1.07 (H1N1), 1.52 (B), and B attack rates of 98 % in the 0 to 4 and 115 % in the 5 to 11 year olds. The level of the other strains relative to A(H3N2) is an assumption: nothing in the paper says that the means are equal, only that equal adult attack rates are not plausible. Q22 is answered by D16. |
| A38 | In the holidays only the schools are closed; no other contact is reduced, in particular not at Christmas. | L | Trial run 1: the H3N2 wave falls by 30 % over the Christmas weeks instead of 94 %. The mobility reductions of the COVID scenarios (work, leisure, visits) are not in this scenario (A28). Q24. |
| A39 | At the start 53.5 % of the agents (share 0.6 from age 25, linear from age 0) carry immunity to B/Victoria worth 0.65 against infection and symptoms, decaying with the half-life of B (6.4 years); the immunity of the other strains is zero. | NE | A placeholder in the direction that the real population was partly immune to B/Victoria from the seasons before 2020, while A(H3N2) had hardly circulated for two years. Neither the share nor the age pattern has a source; children are almost naive, the adults most immune. It replaces A23 for the first season only: from 2023/24 on, `BVic` infections of the run add to it (combinator `min`, A15). The curve is generated from `peak`, the half-life and three years (`MultiSeasonImmunity.Parameters`). Q26, section 12.6. |
| A40 | The prior immunity is given as an entry in the **vaccination history** (product `priorB`), because that is the only way to put an event into the history of an agent through the public API of the library. Consequence: the columns of vaccinated persons in the output count it (about 315,000 of 588,124 agents at the start), and the infection model reads a neutral vaccination entry for every infector who carries it. | L | The neutral entry (infectivity 1.0 for all five strains, also the boost values) is needed, because a strain without an entry would get the SARS-CoV-2 values. A change in the library that adds a past infection to the history would be cleaner. With D19 the same columns also count the seasonal vaccinations; they have to be separated by product (change list, I9). |
| A41 | The coverage of `SK Köln` and `SK Berlin` (RKI KV-Impfsurveillance, 1 dose, statutory insured) applies to **every agent** of the scenario population, whatever its home district. | L | The agent counts suggest that the populations are wider than the cities: 588,124 agents of a 25 % sample is about 2.4 million people against about 1.1 million inhabitants of Köln, and 1,207,780 agents about 4.8 million against about 3.7 million in Berlin (not checked; the persons file may include the surroundings). The surrounding districts may have other coverage. The privately insured are not in the data; RKI states that their behaviour does not differ substantially (not checked). |
| A42 | The coverage of 2025/26 is the **coverage of 2024/25** (confirmed 2026-10-13). | NE | The file ends with 2024/25. The coverage fell by 1.2 to 3.8 points on the total from season to season since 2022/23, so holding it probably overstates 2025/26; the RKI bulletin of September 2026 was not read. Sensitivity: minus 4 points. Replace when the data of 2025/26 exist. |
| A43 | In the 60+ group every agent of a band has the coverage of the band (linear over one year between the bands, as `PriorImmunityConfigGroup`); **persons under 60 are not vaccinated** in V1a. For V1b the coverage of the whole band 18-59 is the coverage of the risk group times a prevalence that is the stratum size divided by the band size, scaled with the 60+ group. | L | Under 60 the data give the coverage only within the persons with an underlying condition. The prevalence (0.11 to 0.39) rests on the scale factor between the strata (statutory insured of the district) and the agents (1.75 for Köln, 3.09 for Berlin), which absorbs the share of the statutory insured and the size of the population of the scenario (A41) and assumes both are the same in all ages. About a fifth as many vaccinated persons as in the 60+ group are left out (section 7.5). Children: no data by district (about 10 % with an underlying condition nationally, 7.1). |
| A44 | (Profile confirmed 2026-10-13 until the RKI weekly data exist.) The campaign runs from 1 October to 31 December: 50 % of the vaccinations of the season by 31 October, 85 % by 30 November, 100 % by 31 December, uniform within each month; the same for every age and every season. | NE | No timing data in the open file; the RKI has weekly data on request (Q27). The shape follows the recommendation to vaccinate in autumn, not a measurement. Vaccinations after 31 December and before 1 October are left out. Sensitivity: uniform over the three months; shifted by four weeks. |
| A45 | Effectiveness by season and strain is the VEBIS value of 7.1 (primary care, all ages); a missing value is taken from the nearest season (B in 2023/24 from 2024/25); H3N2 subclade K in 2025/26 is 0.30 (interim H3N2 2023/24) times 0.4 (the drift factor of A5), that is 0.12. The same effectiveness for every age. | L (NE for 2025/26) | The values are from search summaries of the Eurosurveillance and VEBIS papers, not from the papers; interim estimates may change (7.1). The effectiveness in the old is probably lower than the all-age value, and the 2025/26 value is a proxy built on another proxy. Sensitivity: scale 0.5 and 1.5 on all values. |
| A46 | The effectiveness is split as `p_inf = k * VE` against infection and `p_sym = 1 - (1 - VE)/(1 - p_inf)` against symptoms given infection, **`k = 0.5`** (confirmed 2026-10-13); protection against `seriouslySick` and `critical` given symptoms is zero, as in A14. | NE | The test-negative studies measure the protection against a medically attended illness and do not give the split. With `k = 0` the vaccine does not reduce transmission, with `k = 1` it is fully sterilising (sensitivity). The zero for severe outcomes rests on the hospital VE being close to the primary care VE (44 against 53 % for H1N1, 2023/24); whether this holds for the 60+ group is Q29. |
| A47 | After a vaccination the protection is zero on the day, the full VE from day 14, half of it on day 180 and zero on day 365, linear between the points. | NE | The immune response needs about two weeks and the protection declines within the season; no source was searched for the slope. The decline is probably less steep in the first months and the vaccination of the season is partly gone by the next one. Sensitivity: no decline before day 180. |
| A48 | The vaccinated agents shed as unvaccinated ones (infectivity 1.0 for all strains); every disease status except `seriouslySick` and `critical` is vaccinated; one vaccination per person and season, none in the next season's product; vaccination protection and infection protection are combined by `min` (A15). | L | The effect of vaccination on shedding is not known (NE). A vaccination during an infection is possible in the model and has no effect on it. The same logic as `priorB` (A40) for the neutral `VaccinationParams`. |

---

## 10. Open questions

| # | Question | What is needed to answer it |
|---|---|---|
| Q1 | How is the 2024/25 import split between `H1N1pdm09_2024_25` and `BVic`? | **Proposed** in section 4.3 (sentinel shares); the H3N2 share and the missing weeks remain approximations (A30, A31) |
| Q2 | How to move between seasons? | **Answered by D5** (section 6). |
| Q3 | Vaccination | **D11** postponed it; **answered by D19** (2026-10-13) with the local coverage of section 7.5. Still open: Q27 to Q29 |
| Q4 | Weather and school holidays | **Answered by D7 and D8**; the data are pulled (section 4.4) |
| Q5 | Can the drift factor `r` for subclade K be derived from titre steps instead of chosen? | A protection-versus-log-titre relation with a slope (Coudeville 2010 gives only 50 % at 1:40; reported 50 %-protection titres range from 8 to 260) and the distance from the 2022/23 virus to subclade K |
| Q6 | How big is `P0` for natural infection, and does it differ by subtype? | Household cohort data on reinfection with the same strain |
| Q7 | Sensitivity design for heterosubtypic symptom protection (A4): which values (0, 0.3, 0.7), and which outcome is compared? | Base run finished; decision on outcomes |
| Q8 | Pull the data for the whole period | **Done** (section 4.4). Open: the sentinel gaps (2024/25 KW45, KW50, KW3, KW8; 2025/26 KW45, KW50, KW3, KW8 onward) and the tail of each season after KW7 or KW12 |
| Q9 | Can `infectiousness` of `BVic` be fitted to the simulated wave shape, given that the import already follows the observed share? | The first multi-season run; compare simulated and observed B counts by week |
| Q10 | Should imports be drawn by remaining risk instead of ignoring protection (A19)? | Code change in `RandomInitialInfections`; decision after the first run shows the effect |
| Q11 | Sensitivity runs of the refractory period (0 and 14 days against the 7-day base): which outcome is compared (size of the 2024/25 second wave, share of persons infected twice in a season)? | First multi-season run |
| Q12 | Horizon of the run | **Answered by D6** |
| Q13 | B/Victoria before 2024/25 | **Answered by D9**: one strain `BVic` for 2022/23 to 2024/25 |
| Q14 | Start immunity of season 1 | **Answered by D6**: the horizon starts in 2022/23, where zero immunity is defensible (A1) |
| Q16 | Import level by season | **Answered by D10**: one constant; sensitivity ×0.5 and ×2 (section 4.5) |
| Q17 | Age susceptibility per strain | **Answered by D12** (section 2.4) |
| Q18 | How one grid value maps to five strains | **Answered by D13**: all strains 0.30, one factor γ |
| Q19 | Event-writing settings for four seasons | **Answered by D14**: unchanged |
| Q20 | One generator class or two | **Answered by D15**: one class with a scenario selector |
| Q21 | Range and step of the grid of γ, and whether one γ can reproduce all four seasons (A33). | The grid is implemented provisionally (0.05 to 1.50, step 0.05; the lower end was 0.30 until 2026-10-05); the first multi-season run shows where the fit lies. With the weather-based outdoor fraction γ is expected below 1 (A36). |
| Q22 | Normalise the age tables? | **Answered by D16.** Trial run 2 shows the effect (section 12.2) |
| Q23 | Outdoor fraction: weather (D7) or the fixed pattern, now that the weather lowers it in autumn and spring (A36)? A run with the pattern shows the difference. | A second trial run |
| Q24 | Contact reduction at Christmas and in the holidays beyond the schools (A38): leave it, or add a reduction for work, leisure and visits in the holiday weeks? | Decision; observed behaviour in the holidays |
| Q25 | The import constant of the multi-season scenario | **Answered by D10 (revised)**: 0.01. Still to check: the factor 4 on the single-season scenario of 2025/26 |
| Q26 | How to bring the B/Victoria wave down | Option (b), prior immunity, implemented (D17); its effect is in section 12.6. Whether it is enough or a lower transmissibility of B is also needed (option a) is open |
| Q27 | Timing of the vaccinations within the season (A44). **The placeholder profile is confirmed for the first runs (2026-10-13); the request to the RKI is still to be sent.** | Weekly counts of the KV-Impfsurveillance for Köln and Berlin from the RKI (available on request, 7.1; the RKI contacts exist); until then the placeholder profile. |
| Q28 | Add the risk group of 18 to 59 (V1b)? **Decided for now: no, V1a only (2026-10-13); revisit after the first runs.** About a fifth as many vaccinated persons as the 60+ group (7.5). | A decision after the first run of V1a shows the size of the effect of the 60+ group; needs the prevalence checked against a source (A43). |
| Q29 | Effectiveness: against severe outcomes in the 60+ group, and the value for 2025/26 and for B in 2023/24 (A45, A46). | VEBIS or national hospital VE by age; the final papers of 2023/24 and 2024/25; 2025/26 once published. The VE against hospitalisation decides whether the zero conditional protection against `seriouslySick` stays. |
| Q30 | Does one γ still reproduce the seasons with vaccination (Q21)? The 0.30 fit was made without it (A33). | The first trial run of V1a against the same season without vaccination (the switch of D19); then the fit of γ over the four seasons on V1a. |

---

## 11. Technical obstacles (not assumptions)

All refer to the base scenario (`InfluenzaParameterisation`, `GenerateInfluenzaConfig`, `Scenarios/Cologne`).

- `SEASON_START` and `SEASON_END` are constants of 2025/26; `configure` registers **one** pooled strain `influenza` and
  `importSchedule` builds one window. Multi-season needs the start date, the strains, the import maps per strain and the
  windows as parameters.
- `progressionConfig` sets `recovered -> susceptible` to `fixed(365)` with the comment "no reinfection in a season".
  Shortening it without switching to the explicit immunity model removes immunity (section 5.3). Both have to be done in
  one step, and the comment removed.
- The generator writes no `immunity` group. The explicit model needs a protection set per source strain and target status
  (section 3), generated from the rule.
- The generator has no masks. The policy for 2022/23 needs mask restrictions (`Restriction.ofMask`) on `pt`, `errands`
  and the two shop containers, ended on 2023-01-31.
- `policy.conf` holds the school holidays of 2025/26 only; `leisureOutdoorFraction` is the 2025/26 pattern, and the weather
  helper is not used (section 6.2).
- `EpisimUtils.findValidEntry` returns the default of 1 infection/day before the first map entry and keeps the last value
  after the last entry; every new strain needs explicit zeros (section 4.1).
- The strain parameters in `configure` are for the pooled strain; `ageSusceptibility` (Sauter 2026, H3N2) and
  `infectiousness` (placeholder) have to be set per strain.
- The snapshot format has no version marker (section 6.1).
- Vaccination (D19): no built-in model vaccinates annually, so a new model and a config group are needed (change list, section I); every product needs a neutral `VaccinationParams` entry because the infection model reads the vaccination infectivity of each vaccinated infector (section 7.3); the vaccination columns of the output do not tell the seasonal products from `priorB` (A40).

---

## 12. Trial runs

### 12.1. Trial run 1: season 2022/23, γ = 1 (2026-10-01)

Settings: `RunInfluenzaGamma --scenario Scenarios/Cologne-multiseason --iterations 238 --seeds 1 --gamma 1.0`, first seed (4711),
the config as generated: five strains of 0.30, explicit immunity, 7-day refractory period, weather-based outdoor fraction, masks
until 2023-01-31. The run takes about 7 minutes on 10 cores, including post-processing and the viewer packages; a snapshot is 23 MB,
the run directory 244 MB. The log confirms the explicit model (`Immunity model: ExplicitImmunityModel`). Only the first season was
run, so the results say nothing about the immunity between seasons yet. One seed, so no spread.

**Result: the first season does not look like 2022/23.**

| | Model | Observed |
|---|---|---|
| Take-off of the H3N2 wave, growth per week | about 0.97 (late November to early December) | 0.66 (NRW notifications, end of October to end of November) |
| First H3N2 peak | 2022-12-19 | 2022-12-19 (NRW), 2022-12-12 (ICOSARI), KW50 (RKI) |
| Fall after the first peak, 4 weeks | to about 70 % (3,632 to 2,510 infections per week) | to 6 % (NRW 7,636 to 433), ICOSARI 13.6 to 0.5 |
| H3N2 after Christmas | **second, larger hump** peaking 2023-02-06 (15,771 per week, 4.3 times the first) | none: the wave ended abruptly at the turn of the year |
| B/Victoria | **a wave of 31,000 infections a week** in March (8.5 times the first H3N2 peak), attack rate 31.7 % of the sample, 98 % in the 0 to 4 year olds and 115 % in the 5 to 11 year olds | a small wave: ICOSARI 0.5 to 1.1 per 100,000 in the weeks of the B wave against 13.6 at the H3N2 peak |
| Seriously sick per 100,000 agents | 5.4 in the first hump, **53.6** at the B peak (March) | ICOSARI influenza SARI 13.6 at its peak (December), about 1 in March |
| Persons infected more than once | 54,017 twice, 11,892 three times or more of 588,124 agents, mostly B after H3N2 and B after B | not available |
| Attack rate H3N2 / B | 19.4 % / 31.7 % of the sample | not available |

Counts of agents are in sample units; the counts of `strains.tsv` and `infections.txt` are real units (four times the sample).

**What the run shows.**

1. **B/Victoria is far too strong.** With equal infectiousness (D13) and the age tables of Sauter (D12), the mean susceptibility
   over the ages of the sample is 1.06 for A(H3N2), 1.07 for A(H1N1)pdm09 and **1.52 for B/Victoria**, and B's excess sits in the
   children (5.65 under 12), whose contacts in schools are the most intense. The hazard ratios of the paper are relative to adults
   *within* a subtype, so setting adults to 1.0 in every strain makes B about 1.4 times as susceptible on average, and more as a
   transmitter. One common γ cannot lower B without extinguishing H3N2 (A33, A37).
2. **The first H3N2 hump is cut by the holidays, not by immunity.** After the Christmas holidays about 90 % of the population is
   still susceptible and the wave grows again. The observed wave ended at the turn of the year. In the scenario the only measure in
   the holidays is the closure of the schools to 20 %; no mobility reduction acts on work, leisure or visits (A28, A38).
3. **The take-off is too fast (0.97 against 0.66 per week) and the severe numbers of the first hump too low (5.4 against 13.6)**, which
   points to the level of transmission and the severity, not only to γ. Both depend on the weather-based outdoor fraction (A36).
4. **Reinfection is common in the B wave** (10 % residual risk for the same strain, A27, and none between A and B), which adds to
   the size of the wave.

**What this means for the decisions.** D13 (one γ, equal infectiousness) together with D12 (age tables relative to adults) does not
reproduce even the relation between the two strains of the first season. The choices that follow are open questions Q22 to Q24.

### 12.2. Trial run 2: season 2022/23, γ = 1, age tables normalised (2026-10-01)

Same settings as trial run 1 (first seed, 238 iterations, 7 minutes), with the age tables of D16.

| | Trial run 1 | Trial run 2 | Observed |
|---|---|---|---|
| First H3N2 peak | 2022-12-19, 3,632 per week | identical (the A(H3N2) table is unchanged and B has not started) | NRW peak 2022-12-19 |
| H3N2 second hump | 2023-02-06, 15,771 | 2023-02-13, 15,352 | none |
| B/Victoria peak, infections per week | 30,987 (2023-03-06) | **16,825 (2023-03-13)** | small wave |
| B/Victoria attack rate, sample | 31.7 % | **17.1 %** | not available |
| B attack rate by age: 0 to 4 / 5 to 11 / 12 to 18 / adults | 98 / 115 / 73 / 20 % | 62 / 84 / 53 / 8 % | not available |
| H3N2 attack rate, sample | 19.4 % | 20.3 % | not available |
| Seriously sick per 100,000, peak | 53.6 (March) | **33.7** (late February) | 13.6 (ICOSARI, December); about 1 in March |
| Persons infected three times or more | 11,892 | 5,344 | not available |

**What the normalisation did.** It took the B wave down by about 45 % (peak, attack rate and severe numbers) and left the H3N2 wave
alone, as intended: B is no longer more susceptible than H3N2 on average. **It did not remove the failures of trial run 1:**

1. The B wave is still 4.6 times the first H3N2 peak and the severe peak is 2.5 times the highest ICOSARI value of the season; in the
   weeks of the real B wave the observed severe numbers are about 1 per 100,000, the model has 25 to 34.
2. The H3N2 second hump after Christmas is there (4.2 times the first peak). The first wave is stopped by the holidays, not by
   immunity, and the wave regrows because the closure of the schools to 20 % is the only contact reduction (A38).
3. The B wave is still concentrated in the children (84 % of the 5 to 11 year olds), where infections repeat.
4. The take-off of H3N2 is the same as in run 1 (about 0.97 per week against 0.66).

**Reading.** The remaining failures are not about the relation between the strains. The collapse of the observed wave after the
peak (NRW notifications to 6 % in four weeks, ICOSARI 13.6 to 0.5) needs a drop of the reproduction number far below one in the
Christmas weeks, which the scenario does not produce (A38), and the model grows again in January to March, when the weather-based
outdoor fraction is zero (A36). A lower γ would shrink the January to March waves but also the first hump, whose severe numbers are
already below the observed ones (5.4 against 13.6). The candidates are the contact reduction in the holidays (Q24), the closure
fraction of the schools in the holidays (20 % residual attendance is an assumption of the COVID scenario, A38), and the outdoor
fraction (Q23).

### 12.3. Trial runs 3 to 5: three candidate levers, season 2022/23, γ = 1 (2026-10-01)

Same settings as trial run 2 (first seed, 238 iterations), one lever changed at a time (`MultiSeasonVariant`):

| Run | Lever | Growth per week | First H3N2 peak | Weekly infections 4 weeks after the first peak | H3N2 second hump | B peak | Attack rate H3N2 / B | Severe per 100,000: first hump / peak |
|---|---|---|---|---|---|---|---|---|
| 2 (base) | none | 0.97 | 2022-12-19, 3,632 | 6,259 (172 %) | 2023-02-13, 15,352 | 16,825 | 20.3 / 17.1 % | 5.4 / 33.7 |
| 3 | schools fully closed in the holidays (0 instead of 0.2) | 0.88 | 2022-12-19, 5,587 | 6,774 (121 %) | 2023-02-06, 14,951 | 18,576 | 22.3 / 14.0 % | 9.2 / 24.8 |
| 4 | fixed outdoor pattern instead of the weather | 0.56 | 2022-12-19, 2,956 | 4,456 (151 %) | 2023-02-06, 11,765 | 12,763 | 13.7 / 13.2 % | 5.8 / 29.9 |
| 5 | work and business at 50 % in the Christmas holidays | 0.97 | 2022-12-19, 3,612 | 6,194 (171 %) | 2023-02-06, 15,694 | 17,522 | 20.7 / 16.6 % | 5.3 / 30.8 |
| observed | | 0.66 (NRW) | 2022-12-19 (NRW), 12-12 (ICOSARI) | 6 % (NRW), 10 % (ICOSARI) | none | small wave | not available | 13.6 (ICOSARI) |

**What the three levers show.**

1. **None of them produces the collapse after the first peak.** Four weeks after the peak the infections are 120 to 170 % of the
   peak in every run; the observed values are 6 to 10 %. The closure of the schools and the reduction at work, the two
   contact measures, change the first peak but not the course after it, so the collapse is not a contact-reduction effect in the
   model's terms (A38 is not the cause).
2. **The outdoor fraction acts on the growth, not on the missing collapse:** the fixed pattern brings the take-off to 0.56 per
   week, close to the observed 0.66, and lowers the first peak. The weather-based fraction gives 0.97 (A36).
3. **Closing the schools fully raises the first hump** (5,587 against 3,632; severe numbers 9.2 against 5.4, observed 13.6), because
   the holiday in October delays the early spread, not because it ends the wave.
4. **The B wave stays large in every run** (peaks of 12,800 to 18,600 per week, against a first H3N2 peak of 3,000 to 5,600).

The missing collapse, the second H3N2 hump and the size of the B wave are therefore not explained by the contact measures tried
here. A run of the single-season scenario of 2025/26, which was fitted at an infectiousness of 0.30, shows whether the same shape
is inherent to the model or specific to the first season (section 12.4).

### 12.4. Reference run: the single-season scenario 2025/26 at infectiousness 0.30 (2026-10-01)

`RunInfluenza --scenario Scenarios/Cologne --infectiousness 0.3 --seeds 1`, the committed single-season config (fixed outdoor
pattern, one pooled A(H3N2) strain, `recovered` for 365 days), 238 iterations.

| | Model | Observed |
|---|---|---|
| Peak of the weekly infections / notifications | 2026-02-23, 12,144 per week | NRW 2026-02-02 (4,085), ICOSARI 2026-02-02 |
| Growth during the take-off (steepest weeks) | about 0.85 per week (2026-01-12 to 2026-02-09) | about 0.4 (NRW, December to January) |
| Weekly value four weeks after the peak | **27 %** of the peak | 30 % (NRW) |
| Attack rate | 12.2 % of the sample | not available |
| Seriously sick per 100,000, peak | 16.2 (2026-03-02) | 15.1 (ICOSARI, 2026-02-02) |

**What it shows.**

1. **The collapse after the peak is in the model** when the wave is not cut by holidays: four weeks after the peak the value is 27 %,
   as observed (30 %). So the missing collapse of 2022/23 is not a structural defect of the contact and immunity model.
2. **This season too the model wave is late:** the peak lies three weeks after the observed one, and the take-off is much steeper
   (0.85 against 0.4 per week). The wave starts late and then grows fast, because the import, which is proportional to the notifications,
   is small in the autumn (A17, D10), so the epidemic spends weeks at very low numbers before it takes off.
3. **Reading for 2022/23:** the same lateness explains the shape found in the trial runs. The first H3N2 hump takes off at the end of
   November, reaches its peak just as the Christmas holidays begin, is cut by them while far from saturation (attack rate of about
   2 % by the first week of January), and regrows afterwards. The observed wave had started weeks earlier (NRW notifications 526 in the
   week of 2022-11-07, the model 27 infections), saturated before Christmas and ended with the holidays.

**Hypothesis to test:** the import level (D10), not the contact measures, sets when the first wave of a season starts. A factor on
the import moves the take-off by about `ln(factor) / r` weeks, which is about 1.5 weeks for a factor of 4 and 2.5 weeks for a factor of
10 at r around 0.9. Trial runs 6 and 7 use the factors 4 and 10 on the first season.

### 12.5. Trial runs 6 and 7: the import level, season 2022/23, γ = 1 (2026-10-01)

The import constant of D10 (0.0025 agents per day per weekly NRW case) times 4 and times 10; everything else as trial run 2.

| Run | Import factor | Growth per week | First H3N2 peak | After the first peak, weekly infections | H3N2 second hump | B peak | Attack rate H3N2 / B | Severe per 100,000: first hump / peak |
|---|---|---|---|---|---|---|---|---|
| 2 (base) | 1 | 0.97 | 2022-12-19, 3,632 | 4 weeks later 172 % of the peak | 2023-02-13, 15,352 | 16,825 | 20.3 / 17.1 % | 5.4 / 33.7 |
| 6 | **4** | **0.69** | 2022-12-19, 16,724 | 4 weeks later **44 %** | 2023-01-09, 7,675 (46 % of the first peak) | 20,200 | 20.2 / 18.9 % | 27.9 / 30.4 |
| 7 | 10 | 0.66 | 2022-12-19, 20,714 | 4 weeks later 31 % | 2023-01-09, 7,740 | 21,518 | 22.0 / 19.8 % | 35.4 / 35.4 |
| observed | | 0.66 (NRW) | 2022-12-19 (NRW), 12-12 (ICOSARI) | 6 % (NRW), 10 % (ICOSARI) | none | small wave | not available | 13.6 (ICOSARI) |

**What it shows.**

1. **The import level is the lever of the first wave.** With a factor of 4 the take-off is 0.69 per week (observed 0.66), and the
   weekly infections follow the NRW notifications one to one for the first six weeks of the wave (477 against 526, 1,046 against 1,122,
   2,150 against 2,112 in the weeks of 7 and 14 November and 21 November). The wave then peaks in the observed week, and the
   second hump after Christmas is smaller than the first, not four times larger. The hypothesis of section 12.4 holds.
2. **A factor of 10 adds little to a factor of 4** (growth 0.66, peak 20,714); the imported share of the infections at the peak is
   about 3 % at a factor of 4 and about 8 % at a factor of 10 (base: under 1 %), so a factor of 4 does not reproduce the
   notifications through the input (A17).
3. **With a factor of 4 the first hump is too large in severe numbers** (27.9 against 13.6 per 100,000), so the common γ would
   have to come down; the pair (import factor, γ) is what the first wave fixes.
4. **After the first peak the wave does not collapse.** It falls by a third in the Christmas week and then stays at about 7,400
   infections a week for four weeks (R close to 1), where the observed ICOSARI value falls to 0.5 per 100,000. This plateau is
   H3N2 only; it is not explained by the contact measures of section 12.3.
5. **The B wave is not touched by the import level:** it peaks at 20,000 to 21,500 per week in every run, with 19 % attack rate and
   23 to 30 severe cases per 100,000 in the weeks of March, where about 1 per 100,000 is observed. B/Victoria meets a population
   without any immunity to it (A23, A1) and grows with a reproduction number clearly above one in January to March.

**Open questions that follow:** Q25, the import constant for the multi-season scenario (D10 asked for one constant in all seasons;
the factor of 4 is a candidate, and it should be checked on the single-season scenario of 2025/26, whose peak is three weeks late as
well); Q26, how to bring the B wave down (a lower transmissibility of B than of A(H3N2), which gives up the equal infectiousness of D13
for B, or a population that is partly immune to B at the start, which gives up A23 for B, or both).


### 12.6. Trial runs 8 and 10: prior immunity to B/Victoria, season 2022/23, γ = 1 (2026-10-01)

Import ×4 (D10), normalised age tables (D16), seed 4711, 238 iterations. Only the maximum share of the prior immunity (D17, A39) differs.

| Run | Max share | H3N2 growth/day | H3N2 first peak | B peak (weekly infections) | Attack H3N2 / B (%) | Severe peak, first hump (per 100,000) |
|---|---|---|---|---|---|---|
| 6 | 0 (none) | 0.69 | 2022-12-19, 16,724 | 2023-02-27, 20,200 | 20.2 / 18.9 | 27.9 |
| 8 | 0.6 | 0.85 | 2022-12-19, 14,500 | 2023-03-13, 12,978 | 21.3 / 11.6 | 24.5 |
| 10 | 0.9 | 0.58 | 2022-12-19, 16,027 | 2023-03-13, 9,846 | 21.3 / 9.6 | 28.4 |

Reading: the prior immunity lowers the B wave (peak −36 % at 0.6, −51 % at 0.9) and delays it by two weeks, but the B peak stays at 60 to 80 % of the H3N2 peak, while the sentinel shows B at about 12 % of the H3N2 peak. The growth rate of H3N2 differs between runs 8 and 10 without a systematic cause (one seed each); the single-seed noise in the first weeks is of that size. Prior immunity alone does not close the gap, so a lower transmissibility of B (Q26 option a) or a different distribution of the immunity is needed.

### 12.7. Trial runs 11 and 12: lower infectiousness of B/Victoria, season 2022/23, γ = 1 (2026-10-01)

Prior immunity at the maximum share 0.6 (D17), import ×4 (D10); only the factor on the infectiousness of `BVic` (variant `bvicInfectiousnessFactor`, Q26 option a) differs. The runs used the sentinel table before the change of the reference data (section 13), so they are comparable with run 8 and with each other.

| Run | Factor on B | H3N2 first peak | B peak (weekly infections) | B peak / H3N2 peak | Attack H3N2 / B (%) |
|---|---|---|---|---|---|
| 8 | 1.0 | 14,500 | 12,978 | 0.90 | 21.3 / 11.6 |
| 11 | 0.8 | 16,051 | 8,389 | 0.52 | 20.8 / 9.2 |
| 12 | 0.7 | 16,051 | 6,725 | 0.42 | 21.2 / 7.5 |

Reading: the B peak falls by about 15 % of its value for every 0.1 of the factor. At 0.7 the B peak is still four times the ratio of the sentinel (about 0.12), so the lever alone does not reach it either; the H3N2 hump is the same in runs 11 and 12 (same seed, same events until B matters).

### 12.8. Trial run 13: base scenario on the new reference data, season 2022/23, γ = 1 (2026-10-01)

Base scenario (import ×4, prior B immunity 0.6, factor on B 1.0), sentinel table from FluNet (section 13), seed 4711, 238 iterations.

| Quantity | Model | Observed (IfSG NRW, FluNet) |
|---|---|---|
| H3N2 growth per day | 0.60 | 0.66 |
| H3N2 first peak | 2022-12-19, 16,017 infections per week | week of 2022-12-19 (IfSG W51), 7,636 notifications |
| B peak | 2023-02-13, 10,938 | about 2023-03-20 (FluNet), about 0.12 of the H3N2 peak in the notifications |
| B peak / H3N2 peak | 0.68 | 0.12 |
| Attack H3N2 / B (%) | 19.8 / 13.6 | not observable |

Reading: growth and time of the H3N2 peak agree with the data; the maximum is the open point (the model counts infections, the notifications are a fraction of them, γ and the reporting share are not separated yet). The B wave comes five weeks too early and is six times too large relative to H3N2, so the timing of B is a second error besides its size.

### 12.9. Trial runs 14 and 15: timing of B/Victoria, season 2022/23, γ = 1 (2026-10-01)

Cause of the early B wave in run 13: the import of B is small until January (2 agents in November, 11 in December, 70 in January, 232 in March, as the sentinel has it), but B grows from these few seeds on its own, because its reproduction number is above 1 already in winter (800 infections per week in December). So the timing of B is set by its transmissibility, not by the import. Same base scenario as run 13; only the factor on the infectiousness of `BVic` differs.

| Run | Factor on B | B peak | B peak (weekly infections) | B peak / H3N2 peak | Attack H3N2 / B (%) |
|---|---|---|---|---|---|
| 13 | 1.0 | 2023-02-13 | 10,938 | 0.68 | 19.8 / 13.6 |
| 14 | 0.6 | 2023-03-27 | 5,164 | 0.32 | 21.8 / 4.8 |
| 15 | 0.5 | 2023-03-27 | 2,226 | 0.14 | 21.4 / 2.8 |

Observed: B peak about 2023-03-20, ratio to the H3N2 peak about 0.12 in the IfSG notifications (0.26 in the sentinel detections, which depend on the testing). A factor of about 0.5 to 0.55 matches size and timing of B in this season. No epidemiological reason for B being half as infectious as A(H3N2) is known to us; the factor absorbs everything that is not modelled (for example other prior immunity, a different age pattern of the contacts that matter for B), and it has to be checked in the seasons 2023/24 and 2024/25, where B is a minor strain again.

### 12.10. Trial run 16: four seasons, factor 0.5 on B, γ = 1 (2026-10-01)

Whole horizon (1,330 iterations, 2022-09-26 to 2026-05-17), seed 4711, base scenario with the factor 0.5 on the infectiousness of `BVic` (run 15 for the first season). Weekly infections of the model against the weekly IfSG notifications of NRW (the model counts all infections, the notifications a fraction of them, so only the ratio between seasons and the timing are comparable).

| Season | Model peak (infections per week) | Week of model peak | IfSG peak (notifications) | Week of IfSG peak | Ratio model/IfSG |
|---|---|---|---|---|---|
| 2022/23 | 16,008 (H3N2) | 2022-12-19 | 7,636 | 2022-12-19 | 2.1 |
| 2023/24 | 13,340 (H1N1pdm09) | 2024-02-05 | 4,557 | 2024-01-29 | 2.9 |
| 2024/25 | 3,081 (H1N1pdm09 1,192, B 2,116) | 2025-02-24 | 9,037 | 2025-01-27 | 0.3 |
| 2025/26 | 15,976 (H3N2 K) | 2026-02-16 | 4,085 | 2026-02-02 | 3.9 |

Attack rates over the horizon: H3N2 2022/23 21.4 %, H1N1pdm09 2023/24 20.9 %, B 6.4 % (of which 2.8 % in 2022/23), H1N1pdm09 2024/25 1.6 %, H3N2 K 17.9 %.

Reading:
- The timing is good in 2022/23 and 2023/24 (0 and 1 week), but the peak of 2025/26 is two weeks late, that of 2024/25 four weeks late.
- The size is not: the model gives a strong season whenever a strain is new (about 16,000), but a weak 2024/25 (3,000) where the data show the largest season of the four. Two strains of the same subtype or lineage carry little in the model, because the H1N1pdm09 of 2023/24 has left a strong immunity against the H1N1pdm09 of 2024/25 (half-life 6.4 years, drift 0.4 only) and `BVic` has the prior immunity and the B wave of 2022/23. The data say that a season with these two strains was again large, so either the protection after an infection is lower or fades faster than assumed, or the drift between the seasons is larger (Q21, the parameters of section 5).
- 2025/26 is the strongest season of the model against the weakest of the data (ratio 3.9), but the new strain H3N2 K is the one with the full susceptibility; the level of the whole scenario therefore does not fit with one γ (the model/IfSG ratio is 0.3 to 3.9).

### 12.11. Runs 17 to 19: immunity sensitivity on the whole horizon (2026-10-01)

Cause to test (section 12.10): the immunity carried from one season to the next is too strong for strains of the same subtype. Three runs on the whole horizon, factor 0.5 on B, γ = 1, seed 4711, only the immunity curves differ from run 16 (variant field `immunity`, `MultiSeasonImmunity.Parameters`).

| Run | Change against run 16 | Peak 2022/23 | Peak 2023/24 | Peak 2024/25 | Peak 2025/26 | Attack H1N1pdm09 2024/25 (%) |
|---|---|---|---|---|---|---|
| 16 | none | 16,008 | 13,340 | 3,081 (peak 2025-02-24) | 15,976 | 1.6 |
| 17 `i_pair05` | relation of the two A(H1N1)pdm09 strains 0.5 instead of 1.0 | 16,008 | 13,340 | 6,281 (2025-03-03) | 15,081 | 7.4 |
| 18 `i_hl05` | all half-lives halved (H3N2 2.05, H1N1pdm09 and B 3.2 years) | 16,541 | 14,733 | 4,067 (2025-02-24) | 14,524 | 2.0 |
| 19 `i_both` | both | 16,541 | 14,733 | 8,677 (2025-02-24) | 16,048 | 10.4 |
| IfSG (notifications) | | 7,636 | 4,557 | 9,037 (2025-01-27) | 4,085 | |

Reading:
- The relation between the two H1N1pdm09 strains is the lever of 2024/25: at 0.5 the season doubles, with the halved half-lives it nearly triples. The half-lives alone change little, because the infection of 2023/24 lies only one year back.
- Run 19 matches the size of 2024/25 (ratio model/IfSG 1.0), but then the other three seasons are two to four times too large against the data (ratios 2.2, 3.2, 3.9). Lowering γ for all would bring those down and the 2024/25 season with them; the data show 2024/25 as the largest season while the model has it as the smallest, so the problem is not only the immunity.
- The peak of 2024/25 stays four weeks late (2025-02-24 against 2025-01-27) in every variant. The immunity does not move it, so the cause is the import or the transmission in December and January 2024/25 (the weather and the Christmas holidays are the same in all runs), not the immunity.

### 12.12. Timing of the season 2024/25, run 19 (2026-10-01)

Weekly infections of the model (all of them) against the notifications of IfSG NRW; imports are the agents infected from outside (`diseaseImport.tsv`).

| Week | Model H1N1pdm09 | Model B | Import H1N1pdm09 | Import B | IfSG |
|---|---|---|---|---|---|
| 2024-12-16 | 371 | 269 | 88 | 44 | 627 |
| 2025-01-06 | 932 | 142 | 344 | 188 | 2,008 |
| 2025-01-27 | 3,377 | 962 | 1,148 | 984 | 9,037 |
| 2025-02-24 | 6,639 | 2,038 | 540 | 1,108 | 6,567 |
| 2025-03-10 | 5,458 | 1,978 | 252 | 564 | 3,063 |
| 2025-03-31 | 3,005 | 1,279 | 52 | 188 | 743 |

Findings:
- The import does not cause the late peak. It follows the shape of the IfSG notifications (centred three-week mean) and peaks in the week of 2025-01-27, as the data do.
- The model grows slower than the data in the rise (factor 1.5 per week from 2025-01-06, the notifications about 2) and falls much slower after the peak (the data lose 60 % in the four weeks after the peak, the model 18 %). The ratio model/IfSG is 0.5 in January, 1.3 at the model peak and 5.8 on 2025-03-31.
- The same flat decline is in 2022/23 (four weeks after the peak: model 45 % of the peak, notifications 6 %), so it is a property of the whole scenario and not of the season 2024/25.
- Imports are 20 to 30 % of the infections around the peaks (D10, ×4), and they come in at a level that follows the decline of the notifications; they cannot make the decline steeper than the notifications are, but the constant of D10 was chosen on the growth of the first season only, and at this level the imports keep a decaying epidemic alive. The notifications of the weeks around Christmas (reporting delays) also distort the shape of the import.

### 12.13. Run 20: smaller import, whole horizon (2026-10-01)

Parameters of run 19 (`i_both`), import constant halved (`importFactor` 0.5, 0.005 agents per day per weekly case). The run with 0.25 was started and stopped, because the direction was clear from 0.5.

| Season | Peak week, run 19 | Peak week, import ×0.5 | Peak (infections per week), run 19 / ×0.5 | IfSG peak week |
|---|---|---|---|---|
| 2022/23 | 2022-12-19 | 2023-01-30 | 16,541 / 13,714 | 2022-12-19 |
| 2023/24 | 2024-02-05 | 2024-03-04 | 14,733 / 13,908 | 2024-01-29 |
| 2024/25 | 2025-02-24 | 2025-03-03 | 8,677 / 7,113 | 2025-01-27 |
| 2025/26 | 2026-02-09 | 2026-02-16 | 16,048 / 16,923 | 2026-02-02 |

Reading: the smaller import delays every peak, by six weeks in 2022/23 and four in 2023/24, and lowers the peaks only a little. The import sets the timing of the season, so ×4 (D10) stays, and the flat decline after the peak (section 12.12) does not come from the import. The cause has to be in the transmission after the peak (school holidays, weather, the contact structure) or in the reporting of the notifications.

### 12.14. Check of the vaccination model without a simulation (2026-10-13)

A harness (not part of the repository) loads the generated `Scenarios/Cologne-multiseason/config.xml` with the groups of `InfluenzaScenario`, runs `config.checkConsistency()` (the startup check of the `immunity` group passes with the four products), builds 588,124 agents with the ages of `population-ages.tsv`, and calls `SeasonalVaccinationModel` for every day from 2022-09-26 to 2023-01-15. All agents are susceptible, so this tests the draw, not the epidemic.

| Band | Agents | Vaccinated | Coverage of the run | Coverage of the table (7.5) |
|---|---|---|---|---|
| 0-59 | 444,575 | 0 | 0.00 % | 0 |
| 60-69 | 59,224 | 20,120 | 33.97 % | 34.21 % |
| 70-79 | 41,029 | 19,799 | 48.26 % | 47.95 % |
| 80+ | 43,296 | 22,645 | 52.30 % | 52.31 % |

- The differences are 1.2 standard errors or less (the draw noise of one run). Nobody is vaccinated twice in the season.
- The campaign has 1.6 % of the vaccinations by 1 October (the first day), 50.2 % by 31 October, 85.4 % by 30 November and 100 % by 31 December: the profile of A44.
- The model takes 5 seconds for the 112 days over the 588,124 agents on the development machine.
- The configuration generated with `withoutVaccination()` equals the committed config before this change, up to the absolute path of the output root of the harness; the progression and the policy file are identical.
- **Berlin (2026-10-13):** the same harness on `Scenarios/Berlin-multiseason` (1,207,780 agents): 60-69 39.49 % (table 39.67), 70-79 55.88 % (55.85), 80+ 61.70 % (61.67), nobody below 60, nobody twice; 50.3 % of the vaccinations by 31 October, 85.2 % by 30 November; 11 seconds for the 112 days. The Berlin config generated without vaccination equals the committed one.
- **Not checked yet:** the behaviour in a simulation (the vaccinated agents getting the protection of the curve, the attack rates by vaccination status, E6 and E7 from the events) and the restart from a snapshot (I3).

### 12.15. Trial run 21: season 2022/23 with vaccination, Cologne, γ = 1 (2026-10-13)

Settings: `RunInfluenzaGamma --scenario Scenarios/Cologne-multiseason --seeds 1 --gamma 1.0 --iterations 238`, seed 4711, the committed config with the vaccination of D19 (V1a), 10 cores, heap 10 GB; about 8 minutes including post-processing, the run directory 490 MB. Nothing was committed to SVN (`EPISIM_OUTPUT` was a plain folder). The check script is a scratch script, not in the repository. One seed and no run without vaccination yet, so this is a check of the mechanism, not a result about the epidemic.

**E6, coverage at the end of the campaign** (from the vaccination events of the run, 62,526 vaccinated agents):

| Band | Agents | Coverage of the run | Table (7.5) | Difference |
|---|---|---|---|---|
| 0-59 | 444,575 | 0.00 % | 0 | none vaccinated |
| 60-69 | 59,224 | 34.07 % | 34.21 % | -0.7 standard errors |
| 70-79 | 41,029 | 47.94 % | 47.95 % | 0.0 |
| 80+ | 43,296 | 52.38 % | 52.31 % | +0.3 |

The model does what the harness of 12.14 showed, inside the simulation. The log line of the model reports 1,012 vaccinated on 1 October and 62,526 by 31 December.

**E7, effect on the infections of the persons aged 60 and over.** Mantel-Haenszel incidence rate ratio over the days, comparing the persons vaccinated for at least 14 days with the others at risk (no infection yet) on the same day:

| Strain | IRR | Cases vaccinated / not | Expected from the curve |
|---|---|---|---|
| A(H3N2) 2022/23 | 0.90 | 7,809 / 12,772 | 0.85 (mean protection over the days 0.137) |
| B/Victoria | 0.80 | 231 / 369 | about 0.62 at the start; less, because for B the prior immunity `priorB` (D17) is better than the vaccine and `min` keeps the better one (A15, A48) |
| all strains | 0.89 | 8,040 / 13,141 | |

- The effect has the right direction and size, but for H3N2 it is **a little smaller than the curve says** (0.90 against 0.85; the Poisson standard error of the ratio is about 0.015, the infections cluster in households, so the true error is larger). Possible reasons not checked: the ratio of persons at risk, the share vaccinated less than 14 days ago in the comparison group (they have partial protection), and noise of one seed. A run without vaccination on the same seed (E8) and a second seed would tell.
- Attack rate of the first infections by age (percent of the agents, whole season): 24.0 under 60, 14.5 (60-69), 15.0 (70-79), 14.9 (80+). The lower rate in the old is the age susceptibility of the strains and the contacts, not only the vaccination (no run without vaccination to compare).
- Vaccination events in the run carry the product (`flu_2022_23`), so I9 can separate them from `priorB` in the analysis; the columns of `vaccinations.tsv` have a column per product (including `priorB` with 1,259,596 on day 1, which is the 314,899 agents of the sample divided by the sample size 0.25).
- The restart from a snapshot (I3) is **not** checked: the snapshots of this run (iteration 100 and 200) lie after the campaign. It needs the run to the snapshot at iteration 300 and a restart into the 2023/24 campaign.

### 12.16. Trial run 22: season 2022/23 without vaccination, Cologne, γ = 1 (2026-10-13)

The same run as 12.15 (seed 4711, 238 iterations, 10 cores) with the config generated by `MultiSeasonVariant.BASE.withoutVaccination()` (no `seasonalVaccination` group and no product; the prior immunity `priorB` stays), in a scratch scenario folder with the same observed files. Because the draw of the vaccination does not use the random stream of the run, the two runs have the same random numbers elsewhere and differ by the vaccination only; the dynamics are chaotic, though, so the difference of one seed pair contains an unknown amount of noise (a second seed pair is needed). Counts are of the 25 % sample.

**Persons with a first infection in the season, percent of the agents of the band:**

| Band | With vaccination | Without | Change |
|---|---|---|---|
| 0-17 | 54.48 | 56.45 | -3.5 % |
| 18-59 | 16.79 | 17.92 | -6.3 % |
| 60-69 | 14.52 | 16.11 | -9.9 % |
| 70-79 | 15.00 | 17.04 | -12.0 % |
| 80+ | 14.85 | 16.64 | -10.7 % |
| **60 and over** | **14.76** | **16.53** | **-10.7 %** |
| all | 21.74 | 23.15 | -6.1 % |

**Episodes by outcome, persons aged 60 and over:**

| | With | Without | Change |
|---|---|---|---|
| Episodes | 21,662 | 24,344 | -11.0 % |
| Showing symptoms | 11,106 | 13,319 | -16.6 % |
| Seriously sick | 857 | 970 | -11.6 % |
| Critical | 99 | 111 | -10.8 % |

Under 60: 121,270 against 129,348 episodes (-6.2 %), 64,869 against 68,874 showing symptoms (-5.8 %), 344 against 395 seriously sick (-12.9 %).

Reading:

- The vaccination lowers the infections of the persons aged 60 and over by **about 11 %**, the symptomatic ones by **about 17 %**, because the share of symptoms among the infections falls (51.3 % against 54.7 %: the part of the effect that acts on the symptom step, `p_sym` of A46).
- **The severe outcomes fall only as much as the infections** (-11.6 % seriously sick, -10.8 % critical): the share seriously sick per episode is 3.96 % against 3.98 %. That is what A46 (no further protection against `seriouslySick` given symptoms) says: the model cannot show a hospital effect beyond the fewer cases. If the hospital effect of the vaccination of the old is the aim, Q29 is the question that decides it.
- **An indirect effect:** the persons under 60, who are not vaccinated, have 3.5 to 6.3 % fewer infections, because fewer old persons carry the infection.
- The peak is on day 85 in both runs (about 2 December), 2,721 against 2,948 infections of all ages on that day (-7.7 %); the wave does not move in time. The weekly ratio for the persons aged 60 and over stays between 0.8 and 1.0 over the whole wave (weeks with few cases are noisy).
- With the single seed the order of the effect is clear (a tenth of the infections of the old, a few percent in the rest), the exact values are not. The comparison of 12.15 (H3N2 incidence rate ratio 0.90 against 0.85 expected) has the same kind of uncertainty.

### 12.17. Trial runs 23 and 24: a second seed, with and without vaccination (2026-10-13)

`--seeds 2 --tasks 1` for both configs (one after the other, 10 GB heap each, about 17 minutes per config), so seed 4711 was run again and seed 7564655870752979346 is new. Counts are of the 25 % sample, first season, γ = 1, 238 iterations.

**The rerun of seed 4711 is identical to the first run in every number below**, with and without vaccination: the runs are reproducible, and the hash draw of the vaccination does not disturb that.

| | Seed 4711 with | without | Change | Seed 7564... with | without | Change |
|---|---|---|---|---|---|---|
| Persons infected, 60 and over | 21,184 | 23,734 | -10.7 % | 22,791 | 23,800 | -4.2 % |
| Persons infected, under 60 | 106,702 | 112,435 | -5.1 % | 113,128 | 112,572 | +0.5 % |
| Episodes, 60 and over | 21,662 | 24,344 | -11.0 % | 23,355 | 24,382 | -4.2 % |
| Showing symptoms, 60 and over | 11,106 | 13,319 | -16.6 % | 12,001 | 13,349 | -10.1 % |
| Seriously sick, 60 and over | 857 | 970 | -11.6 % | 853 | 921 | -7.4 % |
| Critical, 60 and over | 99 | 111 | -10.8 % | 104 | 103 | +1.0 % |
| Episodes, all ages | 142,932 | 153,692 | -7.0 % | 153,217 | 152,227 | +0.7 % |
| Peak day, infections on it | 85, 2,721 | 85, 2,948 | -7.7 % | 88, 2,238 | 88, 2,422 | -7.6 % |

Reading:

- **In the persons aged 60 and over the vaccination lowers infections in both seeds** (-10.7 and -4.2 %, mean -7 %), **symptomatic cases more** (-16.6 and -10.1 %, mean -13 %) and seriously sick persons by about as much as the infections (-11.6 and -7.4 %); the critical persons (about 100) are too few to say anything.
- **In the whole population the effect is not distinguishable from zero with two seeds**: -7.0 % and +0.7 % of the episodes. The unvaccinated under 60 gain in one seed (-5.1 %) and not in the other (+0.5 %). The two runs without vaccination differ by 1 % in the total (153,692 and 152,227), the two runs with vaccination by 7 %, so a part of the difference of seed 4711 is the chaotic divergence of the two runs, not the vaccination.
- **The size of the peak** is 7.6 to 7.7 % lower in both seeds, the day of the peak does not change.
- The spread between the seeds is as large as the effect, so the **order of the effect** (a few to ten percent fewer infections in the old, a tenth to a sixth fewer symptomatic ones) is what the two seeds support, not the values. For a number with an interval the comparison needs at least five seeds per config (E8); that is a run for the cluster, about 17 minutes per two seeds on this machine.

## 13. Reference data (2026-10-01)

The observed reference data of the scenario are the two Episerve datasets named by the project: laboratory-confirmed influenza cases of the RKI IfSG (https://data.episerve.zib.de/dataset/q8399965930733) and the WHO FluNet weekly surveillance of Germany (https://data.episerve.zib.de/dataset/q4242040001970). `Scenarios/Cologne-multiseason/build-reference-data.py` builds `nrw-ifsg-influenza-2022-26.tsv` and `influenza-sentinel-weekly.csv` from the two parquet files in `raw/`.

- The NRW weekly cases are identical to the earlier extract of the RKI file (192 weeks compared).
- The sentinel table now comes from FluNet (`ORIGIN_SOURCE = SENTINEL`): 218 weeks without gaps instead of 83 weeks read from the weekly reports; single counts differ by revisions (for example the samples of 2022-12-05: 350 instead of 296). `B_Victoria` is the total `INF_B`, since B/Yamagata is zero and 774 of the B detections have no lineage.
- Targets for the fit are growth rate, time of the peak and the maximum (all three, as in the COVID scenarios); national hospitalisations are not a target (Cologne and Berlin could not be told apart, and the disease progression for influenza by age is not available). Their agreement is only a plausibility check.
- The infectiousness of 0.30 comes from the fit to the first season, not from COVID; it is open until the fit over all four seasons (Q21). Vaccination coverage is not in the database; it comes from the RKI KV-Impfsurveillance (Zenodo, section 7.5) and is used by D19. The weekly timing of the campaigns (Q27) is still open and goes to the RKI.

## 14. Berlin multi-season scenario (2026-10-01)

`Scenarios/Berlin-multiseason` carries the multi-season design over to Berlin (generator `berlin.GenerateInfluenzaConfig`, argument `berlin-multiseason`; test `BerlinMultiSeasonTest`). What is the same as for Cologne: the five strains, the immunity (explicit model, prior immunity to B, D17), the refractory period of 7 days, the masks of 2022/23, snapshots every 100 days, the import constant ×4 of the single-season value (0.1 agents per day per weekly Berlin case, the same per-capita level as Cologne), the infectiousness 0.30 of all strains with the common factor γ, the weather-based outdoor fraction. What is Berlin's: the contact structure and the calibration parameter 1.6E-5 of the single-season Berlin scenario, the IfSG notifications of Berlin as the driver of the import, the Berlin weather (Open-Meteo, grid cell 52.48 N 13.38 E) and the Berlin school holidays (KMK, with the winter holiday in February and the bridge days).

Open points:
- The age table of the population (`population-ages.tsv`, decision D16) is that of the Berlin persons file (1,207,780 agents, attribute `microm:modeled:age`).
- The infectiousness 0.30 and the factor 0.5 on B were found for Cologne (sections 12.1 to 12.9); for Berlin they are the first guess, and γ is what the calibration run has to find. The Berlin contact structure has no seasonality factors on work, school and errands (the Cologne one has 0.5), so γ will not be the same.
- The Berlin base population is read from the VSP SVN at the start of every run, as for the single-season Berlin scenario.
- Start-up check (2026-10-01): on the 16 GB development machine the Berlin run reads the population (1,207,780 agents; the prior immunity reaches 52.8 % of them) and the events and starts the simulation without errors, but with a heap of 14 GB it swaps and needs about 48 seconds per day (about three hours for the first season), so the calibration runs belong on the cluster.

### 14.1. Calibration run plan (2026-10-01)

Berlin, whole horizon (1,330 iterations), γ = 0.6, 0.8 and 1.0, two seeds, on a node with 12 cores and 64 GB: three runs in parallel (`--tasks 3`, 4 threads each, heap 48 GB for the three; one Berlin run needs about 14 GB), so the second seed follows the first. Decision rule after the first hour: if the runs are not beyond about day 270, the two waves do not fit in twelve hours and the second wave is dropped.

