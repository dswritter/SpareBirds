// Copies the generated design tokens (design/dist/tokens.css, built from
// design/tokens.json by `node design/build-tokens.mjs`) into the web app.
// The copy is committed so the app also builds when only web/ is deployed.
import { copyFileSync, existsSync, readFileSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const src = resolve(here, "../../design/dist/tokens.css");
const dest = resolve(here, "../src/styles/tokens.css");
if (existsSync(src)) {
  if (!existsSync(dest) || readFileSync(src, "utf8") !== readFileSync(dest, "utf8")) {
    copyFileSync(src, dest);
    console.log("tokens.css synced from design/dist");
  }
}
