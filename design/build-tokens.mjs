#!/usr/bin/env node
// Generates platform token files from design/tokens.json:
//   design/dist/tokens.css          -> web (CSS variables; Tailwind reads these)
//   design/dist/SpareBirdsTokens.kt   -> Android (Jetpack Compose)
//   design/dist/SpareBirdsTokens.swift-> iOS (SwiftUI)
// Usage: node design/build-tokens.mjs
import { readFileSync, writeFileSync, mkdirSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const t = JSON.parse(readFileSync(join(here, "tokens.json"), "utf8"));
const out = join(here, "dist");
mkdirSync(out, { recursive: true });

const kebab = (s) => s.replace(/([a-z0-9])([A-Z])/g, "$1-$2").toLowerCase();
const hex = (h) => h.replace("#", "").toUpperCase();
const header = "Generated from design/tokens.json by design/build-tokens.mjs. Do not edit by hand.";

// ---------- CSS
const css = [`/* ${header} */`, ":root {"];
for (const [k, v] of Object.entries(t.color)) css.push(`  --color-${kebab(k)}: ${v.value};`);
for (const [k, v] of Object.entries(t.category)) {
  css.push(`  --cat-${k}: ${v.fill};`, `  --cat-${k}-text: ${v.text};`);
}
for (const [k, v] of Object.entries(t.radius)) css.push(`  --radius-${k}: ${v}px;`);
for (const [k, v] of Object.entries(t.space)) css.push(`  --space-${k}: ${v}px;`);
for (const [k, v] of Object.entries(t.type)) {
  css.push(`  --text-${k}: ${v.size}px;`, `  --leading-${k}: ${v.line};`);
}
css.push(`  --font-display: "${t.font.display.family}", Georgia, serif;`);
css.push(`  --font-ui: "${t.font.ui.family}", system-ui, sans-serif;`);
css.push("}", "");
writeFileSync(join(out, "tokens.css"), css.join("\n"));

// ---------- Kotlin (Compose)
const kt = [
  `// ${header}`,
  "package app.sparebirds.design",
  "",
  "import androidx.compose.ui.graphics.Color",
  "import androidx.compose.ui.unit.dp",
  "import androidx.compose.ui.unit.sp",
  "",
  "object SpareBirdsColors {",
  ...Object.entries(t.color).map(([k, v]) => `    val ${k} = Color(0xFF${hex(v.value)})`),
  "}",
  "",
  "enum class SlotCategory(val fill: Color, val text: Color, val label: String) {",
  Object.entries(t.category)
    .map(([k, v]) => `    ${k.toUpperCase()}(Color(0xFF${hex(v.fill)}), Color(0xFF${hex(v.text)}), "${v.label}")`)
    .join(",\n") + ";",
  "}",
  "",
  "object SpareBirdsRadius {",
  ...Object.entries(t.radius).map(([k, v]) => `    val ${k} = ${v}.dp`),
  "}",
  "",
  "object SpareBirdsSpace {",
  ...Object.entries(t.space).map(([k, v]) => `    val ${k} = ${v}.dp`),
  "}",
  "",
  "object SpareBirdsType {",
  ...Object.entries(t.type).map(([k, v]) => `    val ${k}Size = ${v.size}.sp`),
  "}",
  "",
  "object BoardSize {",
  ...Object.entries(t.board.sizes).map(([k, v]) => `    val ${k} = ${v}.sp`),
  "}",
  "",
];
writeFileSync(join(out, "SpareBirdsTokens.kt"), kt.join("\n"));

// ---------- Swift (SwiftUI)
const rgb = (h) => {
  const n = parseInt(hex(h), 16);
  return [(n >> 16) & 255, (n >> 8) & 255, n & 255].map((c) => (c / 255).toFixed(4)).join(", ");
};
const sw = [
  `// ${header}`,
  "import SwiftUI",
  "",
  "public enum SpareBirdsColor {",
  ...Object.entries(t.color).map(([k, v]) => {
    const [r, g, b] = rgb(v.value).split(", ");
    return `    public static let ${k} = Color(red: ${r}, green: ${g}, blue: ${b})`;
  }),
  "}",
  "",
  "public enum SlotCategory: String, CaseIterable, Codable {",
  ...Object.keys(t.category).map((k) => `    case ${k}`),
  "",
  "    public var fill: Color {",
  "        switch self {",
  ...Object.entries(t.category).map(([k, v]) => {
    const [r, g, b] = rgb(v.fill).split(", ");
    return `        case .${k}: return Color(red: ${r}, green: ${g}, blue: ${b})`;
  }),
  "        }",
  "    }",
  "",
  "    public var text: Color {",
  "        switch self {",
  ...Object.entries(t.category).map(([k, v]) => {
    const [r, g, b] = rgb(v.text).split(", ");
    return `        case .${k}: return Color(red: ${r}, green: ${g}, blue: ${b})`;
  }),
  "        }",
  "    }",
  "",
  "    public var label: String {",
  "        switch self {",
  ...Object.entries(t.category).map(([k, v]) => `        case .${k}: return "${v.label}"`),
  "        }",
  "    }",
  "}",
  "",
  "public enum SpareBirdsRadius {",
  ...Object.entries(t.radius).map(([k, v]) => `    public static let ${k}: CGFloat = ${v}`),
  "}",
  "",
  "public enum SpareBirdsSpace {",
  ...Object.entries(t.space).map(([k, v]) => `    public static let ${k}: CGFloat = ${v}`),
  "}",
  "",
  "public enum BoardSize {",
  ...Object.entries(t.board.sizes).map(([k, v]) => `    public static let ${k}: CGFloat = ${v}`),
  "}",
  "",
  "public enum SpareBirdsFont {",
  `    public static let display = "${t.font.display.family.replaceAll(" ", "")}-Regular"`,
  `    public static let ui = "${t.font.ui.family}"`,
  "}",
  "",
];
writeFileSync(join(out, "SpareBirdsTokens.swift"), sw.join("\n"));

console.log("tokens -> design/dist/{tokens.css, SpareBirdsTokens.kt, SpareBirdsTokens.swift}");
