#!/usr/bin/env python3
"""Builds vaccination-coverage-2022-26.tsv for Cologne and Berlin from the RKI KV-Impfsurveillance file.

  raw/KVIS_Impfquoten_Erwachsene.tsv   Rieck, Lottes, Feig, Branke, Steffen (2025), "Inanspruchnahme von Routineimpfungen in
                                       Deutschland - Ergebnisse aus der KV-Impfsurveillance", Zenodo, doi:10.5281/zenodo.18197755

The file holds all of Germany (28 MB) and is not kept in the repository: download it from the Zenodo record and give its path
with --raw (default raw/KVIS_Impfquoten_Erwachsene.tsv). Writes next to this script (Cologne, district 5315) and into
../Berlin-multiseason (district 11000). The age table of each scenario (population-ages.tsv) must exist.
Only the standard library is needed. Run in this folder.

Decision log: docs/influenza-multiseasonal.md, sections 7.5 and 7.6; decision D19; assumptions A41 to A43.
"""
import argparse
import csv
import datetime
import os
import sys

SEASONS = ["2022/23", "2023/24", "2024/25", "2025/26"]
# the file ends with 2024/25; a season without data takes the coverage of the last season with data (A42)
LAST_DATA_SEASON = "2024/25"
BANDS = ["18-29", "30-39", "40-49", "50-59", "60-69", "70-79", "80+"]
BAND_AGES = {"18-29": (18, 29), "30-39": (30, 39), "40-49": (40, 49), "50-59": (50, 59),
             "60-69": (60, 69), "70-79": (70, 79), "80+": (80, 200)}
OLD = ["60-69", "70-79", "80+"]
STANDARD = "Personen ab 60 Jahren"
RISK = "Personen mit Grunderkrankung"
TARGETS = [
    # (folder, district key, district name in the file, label)
    (".", "5315", "SK Köln", "Köln"),
    ("../Berlin-multiseason", "11000", "SK Berlin", "Berlin"),
]
DOI = "doi:10.5281/zenodo.18197755"


def read_ages(path):
    """Agents per age from population-ages.tsv (comment lines start with #, header age<TAB>agents)."""
    ages = {}
    with open(path, encoding="utf-8") as f:
        for line in f:
            if not line.strip() or line.startswith("#"):
                continue
            cols = line.rstrip("\n").split("\t")
            if cols[0] == "age":
                continue
            ages[int(cols[0])] = int(cols[1])
    if not ages:
        sys.exit(f"No ages in {path}")
    return ages


def read_influenza(path, key):
    """{(season, group, band): (coverage percent, stratum size)} of one district for influenza."""
    rows = {}
    with open(path, encoding="utf-8", newline="") as f:
        for r in csv.DictReader(f, delimiter="\t"):
            if r["Impfung"] != "Influenza" or r["Regionalschluessel_Kreis"] != key:
                continue
            if r["Impfquote"] == "NA" or r["Bevoelkerung_Gewicht"] == "NA":
                continue
            rows[(r["Berichtszeitpunkt"], r["Zielgruppe"], r["Altersgruppe"])] = (
                float(r["Impfquote"]), float(r["Bevoelkerung_Gewicht"]))
    return rows


def need(rows, season, group, band, label):
    if (season, group, band) not in rows:
        sys.exit(f"{label}: no value for season {season}, group '{group}', band {band}")
    return rows[(season, group, band)]


def build(raw, folder, key, name, label):
    ages = read_ages(os.path.join(folder, "population-ages.tsv"))
    agents = {b: sum(n for a, n in ages.items() if BAND_AGES[b][0] <= a <= BAND_AGES[b][1]) for b in BANDS}
    rows = read_influenza(raw, key)
    if not rows:
        sys.exit(f"{label}: no influenza rows for district {key} ({name}) in {raw}")

    data = {}
    for season in [s for s in SEASONS if s <= LAST_DATA_SEASON]:
        # stratum size per agent of the 60+ group: absorbs the statutory-insured share and the size of the
        # scenario population (A41, A43)
        size60 = sum(need(rows, season, STANDARD, b, label)[1] for b in OLD)
        scale = size60 / sum(agents[b] for b in OLD)
        for b in BANDS:
            cov_risk, size_risk = need(rows, season, RISK, b, label)
            prevalence = size_risk / (scale * agents[b])
            if b in OLD:
                cov_band = need(rows, season, STANDARD, b, label)[0]
            else:
                cov_band = cov_risk * min(prevalence, 1.0)
            for v in (cov_risk, cov_band):
                if not 0.0 <= v <= 100.0:
                    sys.exit(f"{label}: coverage {v} outside 0 to 100 ({season}, {b})")
            data[(season, b)] = (cov_risk, prevalence, cov_band)

    path = os.path.join(folder, "vaccination-coverage-2022-26.tsv")
    with open(path, "w", encoding="utf-8") as out:
        out.write(
            f"# Seasonal influenza vaccination coverage by age band, {label} ({name}, key {key}), seasons 2022/23 to 2025/26.\n"
            f"# Source: RKI KV-Impfsurveillance, claims data of the statutory insurance physicians (statutory insured only), 1 dose;\n"
            f"#   Rieck et al. 2025, \"Inanspruchnahme von Routineimpfungen in Deutschland\", Zenodo, {DOI}, file\n"
            f"#   KVIS_Impfquoten_Erwachsene.tsv, rows Impfung = Influenza, Regionalschluessel_Kreis = {key}.\n"
            "# coverage_band: percent of ALL persons of the band who are vaccinated in the season; this is the value the model uses.\n"
            "#   Bands 60-69, 70-79, 80+: the coverage of the group 'Personen ab 60 Jahren'.\n"
            "#   Bands 18-29 to 50-59: coverage_risk times prevalence_risk (the file gives these ages only for 'Personen mit Grunderkrankung').\n"
            "# coverage_risk: percent of the persons with an underlying condition who are vaccinated, as in the file.\n"
            "# prevalence_risk: stratum size of the risk group divided by the number of persons of the band; the number of persons is the\n"
            "#   agents of population-ages.tsv times the ratio (stratum size of the group 60+) / (agents aged 60 and over) of the season.\n"
            "# source_season: the season the values are taken from; 2025/26 holds the last season of the file (assumption A42).\n"
            f"# Built by Scenarios/Cologne-multiseason/build-vaccination-data.py on {datetime.date.today()}.\n"
            "# Decision log: docs/influenza-multiseasonal.md, sections 7.5, 7.6; decision D19; assumptions A41 to A43.\n"
            "season\tband\tcoverage_band\tcoverage_risk\tprevalence_risk\tsource_season\n")
        for season in SEASONS:
            source = season if season <= LAST_DATA_SEASON else LAST_DATA_SEASON
            for b in BANDS:
                cov_risk, prevalence, cov_band = data[(source, b)]
                out.write(f"{season}\t{b}\t{cov_band:.2f}\t{cov_risk:.2f}\t{prevalence:.3f}\t{source}\n")
    print(f"{label}: wrote {path} ({len(SEASONS) * len(BANDS)} rows)")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("--raw", default="raw/KVIS_Impfquoten_Erwachsene.tsv",
                        help="the RKI file KVIS_Impfquoten_Erwachsene.tsv (default: %(default)s)")
    args = parser.parse_args()
    if not os.path.isfile(args.raw):
        sys.exit(f"{args.raw} not found; download it from the Zenodo record {DOI}")
    for target in TARGETS:
        build(args.raw, *target)
