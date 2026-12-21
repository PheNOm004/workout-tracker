// Ranks candidate alternatives for every catalogue exercise: similar muscles, different stimulus.
// Usage: node scripts/rank-alternatives.mjs [--out catalogue/alternatives.candidates.json] | node scripts/rank-alternatives.mjs --test
import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import { pathToFileURL } from "node:url";

const root = path.resolve(import.meta.dirname, "..");
const GENERIC_EQUIPMENT = "appropriate resistance";
const STOP = new Set(["the", "with", "to", "of", "a", "and"]);
// Specialty markers: such an exercise is a poor default suggestion unless the source exercise has the marker too.
const EXOTIC = new Set(["banded", "chained", "deficit", "cossack", "landmine", "zercher", "jefferson", "anderson", "pin", "box", "tempo", "paused", "partial", "isometric", "iso", "advanced", "straddle", "tuck", "ring", "rings", "band", "chains", "sled", "kettlebell", "bottoms-up", "ball", "toss", "clean", "snatch", "jerk", "carry", "atlas", "stone", "sandbag", "medicine", "d-ball", "pull", "rack", "block", "wrestler's", "bridge"]);

const tokens = (name) => new Set(name.toLowerCase().replace(/[^a-z0-9 ]+/g, " ").split(/\s+/).filter((t) => t && !STOP.has(t)));
const jaccard = (a, b) => [...a].filter((t) => b.has(t)).length / new Set([...a, ...b]).size;

/** Muscle vector: listed groups at their weight, primary (first) group at 100 unless weighted. */
function muscleVector(entry) {
  const vector = {};
  entry.muscleGroups.forEach((group, index) => {
    vector[group] = entry.muscleWeights?.[group] ?? (index === 0 ? 100 : 100);
  });
  return vector;
}

function cosine(a, b) {
  const keys = new Set([...Object.keys(a), ...Object.keys(b)]);
  let dot = 0, na = 0, nb = 0;
  for (const key of keys) {
    const x = a[key] ?? 0, y = b[key] ?? 0;
    dot += x * y; na += x * x; nb += y * y;
  }
  return na && nb ? dot / Math.sqrt(na * nb) : 0;
}

const equipmentSet = (entry) => new Set(entry.equipment.filter((e) => e !== GENERIC_EQUIPMENT));

/** A twin gives the same stimulus: same equipment (or both generic) and almost the same name words. */
export function isTwin(a, b) {
  const sameEquipment = [...equipmentSet(a)].sort().join("+") === [...equipmentSet(b)].sort().join("+");
  return sameEquipment && jaccard(tokens(a.name), tokens(b.name)) >= 0.6;
}

const WEIGHTED = new Set(["STRENGTH", "CALISTHENICS"]);

/** [relaxed] widens the match for exercises with too few candidates: strength and calisthenics mix, and any shared
 *  top-two muscle counts. */
export function score(a, b, relaxed = false) {
  if (a.loggingType !== b.loggingType) return -1;
  if (a.category !== b.category && !(relaxed && WEIGHTED.has(a.category) && WEIGHTED.has(b.category))) return -1;
  const topTwo = (e) => e.muscleGroups.slice(0, 2);
  if (a.muscleGroups[0] !== b.muscleGroups[0] && !(relaxed && topTwo(a).some((m) => topTwo(b).includes(m)))) return -1;
  let value = cosine(muscleVector(a), muscleVector(b));
  const equipmentA = equipmentSet(a), equipmentB = equipmentSet(b);
  const differentEquipment = equipmentA.size && equipmentB.size && ![...equipmentA].some((e) => equipmentB.has(e));
  if (differentEquipment) value += 0.02;
  if (b.reviewStatus === "REVIEWED_COMPLETE") value += 0.05;
  const exotic = [...tokens(b.name)].some((t) => EXOTIC.has(t) && !tokens(a.name).has(t));
  if (exotic) value -= 0.15;
  if ([...tokens(a.name)].at(-1) === [...tokens(b.name)].at(-1)) value += 0.03;
  if (isTwin(a, b)) value -= 0.5;
  if (a.easierVariationKey === b.key || b.easierVariationKey === a.key || a.harderVariationKeys.includes(b.key) || b.harderVariationKeys.includes(a.key)) value += 0.05;
  return value;
}

/** Top [count] candidates, greedily preferring a different equipment from those already picked. */
export function rankFor(entry, all, count = 8) {
  const strict = rankWith(entry, all, count, false);
  return strict.length >= 3 ? strict : rankWith(entry, all, count, true);
}

function rankWith(entry, all, count, relaxed) {
  const scored = all
    .filter((other) => other.key !== entry.key)
    .map((other) => ({ other, value: score(entry, other, relaxed) }))
    .filter((row) => row.value > (relaxed ? 0.4 : 0.5))
    .sort((x, y) => y.value - x.value || x.other.name.localeCompare(y.other.name));
  const picked = [];
  const seenEquipment = new Set();
  for (const row of scored) {
    const key = [...equipmentSet(row.other)].sort().join("+");
    if (picked.length < count && (!seenEquipment.has(key) || picked.length >= 3)) {
      picked.push(row);
      seenEquipment.add(key);
    }
  }
  for (const row of scored) {
    if (picked.length >= count) break;
    if (!picked.includes(row)) picked.push(row);
  }
  return picked.slice(0, count).map((row) => row.other.key);
}

function selfTest() {
  const all = JSON.parse(fs.readFileSync(path.join(root, "catalogue/exercises.json"), "utf8")).exercises;
  const byName = new Map(all.map((e) => [e.name, e]));
  const names = (name) => rankFor(byName.get(name), all).map((key) => all.find((e) => e.key === key).name);
  const hack = names("Hack Squat");
  assert.ok(hack.includes("Leg Press"), `Hack Squat candidates ${hack}`);
  for (const entry of all) {
    const ranked = rankFor(entry, all);
    assert.ok(!ranked.includes(entry.key), `${entry.name} lists itself`);
    assert.equal(new Set(ranked).size, ranked.length, `${entry.name} has duplicates`);
  }
  const bench = names("Barbell Bench Press");
  assert.ok(!bench.includes("Decline Barbell Bench Press") || bench.indexOf("Decline Barbell Bench Press") > 3, `twin ranked high: ${bench}`);
  console.log("rank-alternatives self-test passed");
}

if (process.argv[1] && import.meta.url !== pathToFileURL(path.resolve(process.argv[1])).href) {
  // imported as a library: no CLI run
} else if (process.argv.includes("--test")) {
  selfTest();
} else {
  const all = JSON.parse(fs.readFileSync(path.join(root, "catalogue/exercises.json"), "utf8")).exercises;
  const outIndex = process.argv.indexOf("--out");
  const out = outIndex >= 0 ? process.argv[outIndex + 1] : null;
  const result = Object.fromEntries(all.map((entry) => [entry.key, rankFor(entry, all)]));
  if (out) fs.writeFileSync(path.join(root, out), `${JSON.stringify(result, null, 1)}\n`);
  const lacking = all.filter((entry) => result[entry.key].length < 3).map((entry) => entry.name);
  console.log(`Ranked ${all.length} exercises; ${lacking.length} have fewer than 3 candidates.`);
  if (lacking.length) console.log(lacking.join("; "));
}
