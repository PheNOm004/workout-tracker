// Builds catalogue/alternatives.json: ranked shortlist (scripts/rank-alternatives.mjs) overlaid with the hand
// curation in catalogue/alternatives.curation.json. Fails on any unknown exercise name or short non-exempt list.
import fs from "node:fs";
import path from "node:path";
import { rankFor } from "./rank-alternatives.mjs";

const root = path.resolve(import.meta.dirname, "..");
const all = JSON.parse(fs.readFileSync(path.join(root, "catalogue/exercises.json"), "utf8")).exercises;
const curation = JSON.parse(fs.readFileSync(path.join(root, "catalogue/alternatives.curation.json"), "utf8"));
const byName = new Map(all.map((e) => [e.name, e]));
const errors = [];
const keyOf = (name, context) => {
  const entry = byName.get(name);
  if (!entry) errors.push(`${context}: unknown exercise "${name}"`);
  return entry?.key;
};

const curated = new Map();
for (const { members, pool } of curation.pools) {
  for (const member of members) {
    const picks = pool.filter((name) => name !== member).slice(0, 4).map((name) => keyOf(name, `pool for ${member}`));
    curated.set(keyOf(member, "pool member"), picks);
  }
}
for (const [name, picks] of Object.entries(curation.explicit)) {
  curated.set(keyOf(name, "explicit"), picks.map((pick) => keyOf(pick, `explicit for ${name}`)));
}
const exempt = new Set(curation.exempt.map((name) => keyOf(name, "exempt")));

const result = {};
const more = {};
for (const entry of all) {
  const picks = (curated.get(entry.key) ?? rankFor(entry, all).slice(0, 4)).filter(Boolean);
  if (picks.length < 3 && !exempt.has(entry.key)) errors.push(`${entry.name}: only ${picks.length} alternatives and not exempt`);
  if (picks.includes(entry.key)) errors.push(`${entry.name}: lists itself`);
  if (new Set(picks).size !== picks.length) errors.push(`${entry.name}: duplicate alternatives`);
  result[entry.key] = picks;
  // The next best ranked candidates, so the swap sheet can still fill four slots after dropping moves the program already has.
  more[entry.key] = rankFor(entry, all, 16).filter((key) => key !== entry.key && !picks.includes(key)).slice(0, 8);
}
if (errors.length) {
  console.error(errors.join("\n"));
  process.exit(1);
}
fs.writeFileSync(path.join(root, "catalogue/alternatives.json"), `${JSON.stringify(result, null, 1)}\n`);
fs.writeFileSync(path.join(root, "catalogue/alternatives-more.json"), `${JSON.stringify(more, null, 1)}\n`);
const withAlternatives = Object.values(result).filter((picks) => picks.length).length;
console.log(`Wrote alternatives for ${withAlternatives} of ${all.length} exercises (${curated.size} hand-curated).`);
