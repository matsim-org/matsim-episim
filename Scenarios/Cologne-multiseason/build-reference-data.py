#!/usr/bin/env python3
"""Builds the observed reference data of the Cologne and Berlin multi-season scenarios from three Episerve datasets in raw/.

  raw/IfSG_Influenzafaelle.parquet            https://data.episerve.zib.de/dataset/q8399965930733  (RKI IfSG, laboratory-confirmed cases)
  raw/VIW_FNT.parquet                         https://data.episerve.zib.de/dataset/q4242040001970  (WHO FluNet, Germany)
  raw/SARI-Hospitalisierungsinzidenz.parquet  https://data.episerve.zib.de/dataset/q0522578154235  (RKI ICOSARI, Germany)

The files are downloaded from https://doip.episerve.zib.de/doip/retrieve/<QID>/<file name>, for example
https://doip.episerve.zib.de/doip/retrieve/Q0522578154235/SARI-Hospitalisierungsinzidenz.parquet.

Writes, here and in ../Berlin-multiseason:
  <region>-ifsg-influenza-2022-26.tsv          notifications, all ages: shape of the import, observed series of plot casCom
  <region>-ifsg-influenza-by-age-2022-26.tsv   notification incidence by age group: observed series of plot symByAge
  germany-icosari-influenza-sari-2022-26.tsv   influenza SARI incidence, all ages: observed series of plot hospNewCas
  germany-icosari-influenza-sari-by-age-2022-26.tsv  influenza SARI incidence by age group, ESTIMATED from SARI Gesamt:
                                               observed series of plot hospByAge
  influenza-sentinel-weekly.csv                FluNet sentinel: timing and subtype split of the import

The age group columns are named as the columns of the model output (post.showingSymptomsByAgeGroup.tsv and
post.seriouslySickByAgeGroup.tsv of ExtractStatusByAgeGroup), which is how the viewer pairs them.

Needs pandas and pyarrow. Run in this folder.
"""
import pandas as pd

IFSG_SOURCE = ("# Source: Episerve dataset q8399965930733 (https://data.episerve.zib.de/dataset/q8399965930733), file\n"
               "#   IfSG_Influenzafaelle.parquet, from Robert Koch-Institut, \"Laborbestätigte Influenzafälle in Deutschland\", CC BY 4.0.\n")
SARI_SOURCE = ("# Source: Episerve dataset q0522578154235 (https://data.episerve.zib.de/dataset/q0522578154235), file\n"
               "#   SARI-Hospitalisierungsinzidenz.parquet, from Robert Koch-Institut, \"SARI-Hospitalisierungsinzidenz\", CC BY 4.0.\n")
SARI_DEFINITION = ("# SARI = ICD-10 J09-J22 main diagnosis; the influenza subgroup additionally has J10 in main or secondary diagnosis.\n")
IFSG_GROUPS = {"00-14": "0-14", "15-59": "15-59", "60+": "60+"}
SARI_GROUPS = {"0-4": "0-4", "5-14": "5-14", "15-34": "15-34", "35-59": "35-59", "60-79": "60-79", "80+": "80+"}

# ---- IfSG: NRW, all ages, 2022-W38 .. 2026-W21 (the horizon of the scenario plus the weeks for the smoothing)
ifsg = pd.read_parquet("raw/IfSG_Influenzafaelle.parquet")
nrw = ifsg[(ifsg.Region_Id == 5) & (ifsg.Altersgruppe == "00+")].set_index("Meldewoche").Fallzahl
weeks = [w for w in nrw.index if "2022-W38" <= w <= "2026-W21"]
with open("nrw-ifsg-influenza-2022-26.tsv", "w", encoding="utf-8") as out:
    out.write("# Weekly laboratory-confirmed influenza notifications (IfSG), Nordrhein-Westfalen (Region_Id 05), all ages (00+).\n"
              "# Source: Episerve dataset q8399965930733 (https://data.episerve.zib.de/dataset/q8399965930733), file\n"
              "#   IfSG_Influenzafaelle.parquet, from Robert Koch-Institut, \"Laborbestätigte Influenzafälle in Deutschland\", CC BY 4.0.\n"
              "# week = ISO reporting week (Meldewoche: the week the health office learned of the case); cases = Fallzahl.\n"
              "# Drives the shape of the influenza import; weeks 2022-W38 and 2026-W21 only serve the smoothing.\n"
              "# Built by build-reference-data.py; the values equal the earlier extract of the RKI file on GitHub.\n"
              "week\tcases\n")
    for w in weeks:
        out.write(f"{w}\t{nrw[w]}\n")

# ---- IfSG: Berlin, all ages, same weeks, for the Berlin multi-season scenario
berlin = ifsg[(ifsg.Region_Id == 11) & (ifsg.Altersgruppe == "00+")].set_index("Meldewoche").Fallzahl
with open("../Berlin-multiseason/berlin-ifsg-influenza-2022-26.tsv", "w", encoding="utf-8") as out:
    out.write("# Weekly laboratory-confirmed influenza notifications (IfSG), Berlin (Region_Id 11), all ages (00+).\n"
              "# Source: Episerve dataset q8399965930733 (https://data.episerve.zib.de/dataset/q8399965930733), file\n"
              "#   IfSG_Influenzafaelle.parquet, from Robert Koch-Institut, \"Laborbestätigte Influenzafälle in Deutschland\", CC BY 4.0.\n"
              "# week = ISO reporting week (Meldewoche); cases = Fallzahl.\n"
              "# Drives the shape of the influenza import; weeks 2022-W38 and 2026-W21 only serve the smoothing.\n"
              "# Built by ../Cologne-multiseason/build-reference-data.py.\n"
              "week\tcases\n")
    for w in weeks:
        out.write(f"{w}\t{berlin[w]}\n")


def wide(rows: pd.DataFrame, week: str, group: str, value: str, groups: dict, what: str, absent=None) -> pd.DataFrame:
    """One row per week of `weeks`, one column per age group (renamed to the model's labels).

    A week without a row gets `absent`; with absent=None it is an error. A row whose value is empty is always an error."""
    rows = rows[rows[group].isin(groups)]
    if rows[value].isna().any():
        raise SystemExit(f"{what}: empty {value} in {rows[rows[value].isna()][week].tolist()}")
    table = rows.pivot(index=week, columns=group, values=value)
    table = table.reindex(index=weeks, columns=list(groups))
    if absent is not None:
        table = table.fillna(absent)
    table = table.rename(columns=groups)
    if table.isna().any().any():
        raise SystemExit(f"{what}: values missing in the weeks {weeks[0]} to {weeks[-1]}")
    return table


# ---- IfSG by age group: notification incidence per 100,000 of the RKI (its population of the region and age group)
for region_id, region, target in [(5, "Nordrhein-Westfalen", "nrw-ifsg-influenza-by-age-2022-26.tsv"),
                                  (11, "Berlin", "../Berlin-multiseason/berlin-ifsg-influenza-by-age-2022-26.tsv")]:
    table = wide(ifsg[ifsg.Region_Id == region_id], "Meldewoche", "Altersgruppe", "Inzidenz", IFSG_GROUPS, f"IfSG {region}",
                 absent=0.0)
    with open(target, "w", encoding="utf-8") as out:
        out.write(f"# Weekly laboratory-confirmed influenza notifications (IfSG) per 100,000, {region} (Region_Id {region_id:02d}),"
                  " by age group.\n" + IFSG_SOURCE +
                  "# week = ISO reporting week (Meldewoche); values = Inzidenz of the RKI for Altersgruppe 00-14, 15-59, 60+\n"
                  "#   (cases of unknown age are left out). The RKI file has no row for a week without cases in the age group:\n"
                  "#   such a week is 0 here. Columns named as the age groups of the model output.\n"
                  "# Observed series only, not an input of the simulation. Built by Cologne-multiseason/build-reference-data.py.\n"
                  "week\t" + "\t".join(table.columns) + "\n")
        for w, row in table.iterrows():
            out.write(w + "".join(f"\t{v:.2f}" for v in row) + "\n")

# ---- ICOSARI: influenza SARI hospitalisation incidence of Germany, all ages; by age group as an estimate
# The RKI publishes SARI by age group only for SARI Gesamt (all causes); SARI Influenza only for 00+. The influenza SARI by
# age group is therefore estimated as SARI Gesamt of the age group times the share of influenza among the SARI cases of
# that age, from Supplementary Table 2 of https://link.springer.com/article/10.1007/s40121-026-01384-7 (season 2024/25:
# influenza 22.5 % of the 0-17 year olds, 15.7 % of the 18-59, 11.4 % of the 60+), the same share in every week and season.
# 17.9 / 23.7 / 31.2 % of the SARI cases of these ages had no specified pathogen (unspecific SARI); assuming influenza is as
# frequent among them as among the cases with a specified cause, the share of influenza is
# influenza / (1 - unspecific): 27.4 % (0-17), 20.6 % (18-59), 16.6 % (60+).
INFLUENZA_SHARE = {"0-4": 0.225, "5-14": 0.225, "15-34": 0.157, "35-59": 0.157, "60-79": 0.114, "80+": 0.114}
UNSPECIFIC_SHARE = {"0-4": 0.179, "5-14": 0.179, "15-34": 0.237, "35-59": 0.237, "60-79": 0.312, "80+": 0.312}
sari = pd.read_parquet("raw/SARI-Hospitalisierungsinzidenz.parquet").dropna(subset=["Hospitalisierungsinzidenz"])
if sari.duplicated(["Kalenderwoche", "Altersgruppe", "SARI"]).any():
    raise SystemExit("SARI: more than one row per week, age group and SARI")
total = wide(sari[sari.SARI == "Influenza"], "Kalenderwoche", "Altersgruppe", "Hospitalisierungsinzidenz",
             {"00+": "incidence"}, "SARI Influenza 00+")
by_age = wide(sari[sari.SARI == "Gesamt"], "Kalenderwoche", "Altersgruppe", "Hospitalisierungsinzidenz", SARI_GROUPS,
              "SARI Gesamt by age")
for group, label in SARI_GROUPS.items():
    by_age[label] = by_age[label] * INFLUENZA_SHARE[group] / (1 - UNSPECIFIC_SHARE[group])
for folder in [".", "../Berlin-multiseason"]:
    with open(f"{folder}/germany-icosari-influenza-sari-2022-26.tsv", "w", encoding="utf-8") as out:
        out.write("# Weekly influenza SARI hospitalisation incidence per 100,000, Germany, all ages (00+), ICOSARI hospital sentinel.\n"
                  + SARI_DEFINITION + SARI_SOURCE +
                  "# week = ISO week of hospital admission (Kalenderwoche); incidence = Hospitalisierungsinzidenz, rows Altersgruppe 00+,\n"
                  "#   SARI Influenza. An order-of-magnitude check only: national, not the city. Recent weeks are still revised.\n"
                  "# Built by Cologne-multiseason/build-reference-data.py.\n"
                  "week\tincidence\n")
        for w, row in total.iterrows():
            out.write(f"{w}\t{row.incidence:.1f}\n")
    with open(f"{folder}/germany-icosari-influenza-sari-by-age-2022-26.tsv", "w", encoding="utf-8") as out:
        out.write("# ESTIMATED weekly influenza SARI hospitalisation incidence per 100,000, Germany, by age group, ICOSARI hospital sentinel.\n"
                  + SARI_SOURCE +
                  "# The RKI gives SARI by age group only for all causes (SARI Gesamt, ICD-10 J09-J22 main diagnosis), influenza SARI\n"
                  "#   only for all ages. value = Hospitalisierungsinzidenz of SARI Gesamt of the age group times the share of influenza\n"
                  "#   among the SARI cases of the age (Supplementary Table 2 of doi:10.1007/s40121-026-01384-7, season 2024/25),\n"
                  "#   corrected for the SARI cases without a specified pathogen (unspecific SARI): influenza / (1 - unspecific),\n"
                  "#   i.e. influenza assumed as frequent among the unspecific cases as among the others:\n"
                  "#   0-4 and 5-14: 22.5 % / (1 - 17.9 %) = 27.4 % (0-17 years); 15-34 and 35-59: 15.7 % / (1 - 23.7 %) = 20.6 %\n"
                  "#   (18-59 years); 60-79 and 80+: 11.4 % / (1 - 31.2 %) = 16.6 % (60+ years).\n"
                  "#   The share of one season is applied to every week, so the estimate is too high outside the influenza waves\n"
                  "#   (other pathogens, e.g. RSV and SARS-CoV-2) and too low at their peaks.\n"
                  "# week = ISO week of hospital admission (Kalenderwoche). Columns named as the age groups of the model output.\n"
                  "# National, not the city; recent weeks are still revised. Observed series only, not an input of the simulation.\n"
                  "# Built by Cologne-multiseason/build-reference-data.py.\n"
                  "week\t" + "\t".join(by_age.columns) + "\n")
        for w, row in by_age.iterrows():
            out.write(w + "".join(f"\t{v:.2f}" for v in row) + "\n")

# ---- FluNet: sentinel specimens of Germany, 2022-09-26 onwards
f = pd.read_parquet("raw/VIW_FNT.parquet")
f = f[(f.ORIGIN_SOURCE == "SENTINEL") & (f.ISO_WEEKSTARTDATE >= "2022-09-26")].copy().reset_index(drop=True)
f["monday"] = pd.to_datetime(f.ISO_WEEKSTARTDATE)
for c in ["AH3", "AH1N12009", "ANOTSUBTYPED", "ANOTSUBTYPABLE", "INF_B", "SPEC_PROCESSED_NB"]:
    f[c] = f[c].fillna(0)
rows = []
for _, r in f.iterrows():
    # season = Sep-Aug year pair, split at ISO week 40
    iso = r.monday.isocalendar()
    start = iso.year if iso.week >= 40 else iso.year - 1
    h3, h1, au = int(r.AH3), int(r.AH1N12009), int(r.ANOTSUBTYPED + r.ANOTSUBTYPABLE)
    b = int(r.INF_B)
    n = int(r.SPEC_PROCESSED_NB)
    pos = h3 + h1 + au + b
    rows.append((f"{start}/{str(start + 1)[2:]}", iso.year, iso.week, r.monday.date(), n, au, h3, h1, b, pos,
                 round(100 * pos / n, 1) if n else ""))
for sentinel_file in ["influenza-sentinel-weekly.csv", "../Berlin-multiseason/influenza-sentinel-weekly.csv"]:
  with open(sentinel_file, "w", encoding="utf-8") as out:
    out.write("# Weekly influenza detections of the sentinel specimens of Germany (WHO FluNet, ORIGIN_SOURCE = SENTINEL).\n"
              "# Source: Episerve dataset q4242040001970 (https://data.episerve.zib.de/dataset/q4242040001970), file VIW_FNT.parquet,\n"
              "#   from the WHO FluMart API, CC BY 4.0.\n"
              "# samples = SPEC_PROCESSED_NB; A_unsubtyped = ANOTSUBTYPED + ANOTSUBTYPABLE; A_H3N2 = AH3; A_H1N1pdm09 = AH1N12009;\n"
              "#   B_Victoria = INF_B (all B: B/Yamagata is zero in the whole period, and part of the B detections carry no lineage, so the\n"
              "#   lineage columns would undercount); influenza_positives = their sum; influenza_positivity_pct derived here.\n"
              "# All weeks are present, also those without detections. Season changes at ISO week 40.\n"
              "# Used for the timing and for the subtype split of the import only, never for its level\n"
              "#   (docs/influenza-multiseasonal.md, sections 4.2, 4.3; assumptions A24, A31).\n"
              "season,iso_year,iso_week,monday,samples,A_unsubtyped,A_H3N2,A_H1N1pdm09,B_Victoria,influenza_positives,influenza_positivity_pct\n")
    for r in rows:
        out.write(",".join(str(x) for x in r) + "\n")
