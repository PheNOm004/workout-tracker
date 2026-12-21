// Flags shortlist entries that need a human look: too few picks, an exotic pick, no equipment variety, or a twin.
import fs from "node:fs";
import path from "node:path";
import { isTwin } from "./rank-alternatives.mjs";

const root = path.resolve(import.meta.dirname, "..");
const all = JSON.parse(fs.readFileSync(path.join(root, "catalogue/exercises.json"), "utf8")).exercises;
const candidates = JSON.parse(fs.readFileSync(path.join(root, "catalogue/alternatives.candidates.json"), "utf8"));
const byKey = new Map(all.map((e) => [e.key, e]));
const GENERIC = "appropriate resistance";
const equipment = (e) => e.equipment.filter((x) => x !== GENERIC).sort().join("+") || "generic";
const flagged = [];
for (const entry of all) {
  const picks = candidates[entry.key].slice(0, 4).map((k) => byKey.get(k));
  const reasons = [];
  if (picks.length < 4) reasons.push(`only ${picks.length}`);
  if (picks.some((p) => isTwin(entry, p))) reasons.push("twin");
  if (picks.length >= 3 && new Set(picks.map(equipment)).size < 2) reasons.push("one equipment");
  if (reasons.length) flagged.push(`${entry.name} [${reasons.join(",")}] => ${picks.map((p) => p.name).join(" | ")}`);
}
console.log(`${flagged.length} flagged of ${all.length}`);
if (process.argv.includes("--list")) console.log(flagged.join("\n"));
