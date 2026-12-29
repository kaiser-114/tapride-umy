import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import bubblewrap from '@bubblewrap/core';

const { ConsoleLog, TwaGenerator, TwaManifest } = bubblewrap;

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const manifestPath = path.resolve(__dirname, 'twa-manifest.json');
const outDir = path.resolve(__dirname, '..', 'twa-build');

async function main() {
  fs.rmSync(outDir, { recursive: true, force: true });
  fs.mkdirSync(outDir, { recursive: true });

  const twaManifest = await TwaManifest.fromFile(manifestPath);

  const envVersionName = process.env.APP_VERSION_NAME?.trim();
  if (envVersionName) {
    const normalized = envVersionName.replace(/^v/i, '');
    if (normalized) {
      twaManifest.appVersionName = normalized;
    }
  }

  const envVersionCode = process.env.APP_VERSION_CODE?.trim();
  if (envVersionCode) {
    const parsedCode = Number.parseInt(envVersionCode, 10);
    if (!Number.isInteger(parsedCode) || parsedCode <= 0) {
      throw new Error(`Invalid APP_VERSION_CODE: ${envVersionCode}`);
    }
    twaManifest.appVersionCode = parsedCode;
  }

  const log = new ConsoleLog('twa-generator');
  const generator = new TwaGenerator();
  await generator.createTwaProject(outDir, twaManifest, log);

  const gradlewPath = path.join(outDir, 'gradlew');
  const buildGradlePath = path.join(outDir, 'app', 'build.gradle');
  if (!fs.existsSync(gradlewPath) || !fs.existsSync(buildGradlePath)) {
    throw new Error(`Expected generated files missing in ${outDir}`);
  }

  console.log(
    `Generated TWA project at ${outDir} (packageId=${twaManifest.packageId}, version=${twaManifest.appVersionName} [${twaManifest.appVersionCode}])`,
  );
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
