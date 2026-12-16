import fs from "node:fs";
import path from "node:path";

const root = process.cwd();
const gradlePath = path.join(root, "android", "app", "build.gradle.kts");

function usage() {
  console.log("Usage: node scripts/bump-android-version.mjs <versionName> [versionCode]");
  console.log("Example: node scripts/bump-android-version.mjs 2.7.21");
  console.log("If versionCode is omitted, it increments the current versionCode by 1.");
}

const versionName = process.argv[2];
if (!versionName || ["-h", "--help"].includes(versionName)) {
  usage();
  process.exit(versionName ? 0 : 1);
}

if (!/^\d+\.\d+\.\d+$/.test(versionName)) {
  console.error(`Invalid versionName: ${versionName}. Expected format: x.y.z`);
  process.exit(1);
}

const source = fs.readFileSync(gradlePath, "utf8");
const codeMatch = source.match(/versionCode\s*=\s*(\d+)/);
const nameMatch = source.match(/versionName\s*=\s*"([^"]+)"/);

if (!codeMatch || !nameMatch) {
  console.error("Could not find versionCode/versionName in android/app/build.gradle.kts");
  process.exit(1);
}

const currentCode = Number(codeMatch[1]);
const currentName = nameMatch[1];
const nextCode = process.argv[3] ? Number(process.argv[3]) : currentCode + 1;

if (!Number.isInteger(nextCode) || nextCode <= 0) {
  console.error(`Invalid versionCode: ${process.argv[3]}`);
  process.exit(1);
}
if (nextCode <= currentCode) {
  console.error(`versionCode must be greater than current (${currentCode}). Got: ${nextCode}`);
  process.exit(1);
}

const next = source
  .replace(/versionCode\s*=\s*\d+/, `versionCode = ${nextCode}`)
  .replace(/versionName\s*=\s*"[^"]+"/, `versionName = "${versionName}"`);

if (next === source) {
  console.error("No version fields were updated.");
  process.exit(1);
}

fs.writeFileSync(gradlePath, next, "utf8");

console.log(`Android version bumped: ${currentName} (${currentCode}) -> ${versionName} (${nextCode})`);
console.log("");
console.log("Next steps:");
console.log(`  git add android/app/build.gradle.kts`);
console.log(`  git commit -m "chore(android): bump to v${versionName}"`);
console.log(`  git tag android-v${versionName}`);
console.log(`  git push origin main`);
console.log(`  git push origin android-v${versionName}`);
