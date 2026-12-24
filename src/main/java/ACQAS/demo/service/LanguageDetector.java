package ACQAS.demo.service;

import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

@Component
public class LanguageDetector {

	private static final Map<String, String> EXTENSION_MAP = Map.ofEntries(
			Map.entry("java", "Java"),
			Map.entry("py", "Python"),
			Map.entry("js", "JavaScript"),
			Map.entry("mjs", "JavaScript"),
			Map.entry("cjs", "JavaScript"),
			Map.entry("jsx", "JavaScript (JSX)"),
			Map.entry("ts", "TypeScript"),
			Map.entry("tsx", "TypeScript (TSX)"),
			Map.entry("cpp", "C++"),
			Map.entry("cc", "C++"),
			Map.entry("cxx", "C++"),
			Map.entry("hpp", "C++"),
			Map.entry("c", "C"),
			Map.entry("h", "C/C++"),
			Map.entry("cs", "C#"),
			Map.entry("go", "Go"),
			Map.entry("rs", "Rust"),
			Map.entry("php", "PHP"),
			Map.entry("rb", "Ruby"),
			Map.entry("kt", "Kotlin"),
			Map.entry("kts", "Kotlin"),
			Map.entry("swift", "Swift"),
			Map.entry("sql", "SQL"),
			Map.entry("html", "HTML"),
			Map.entry("htm", "HTML"),
			Map.entry("css", "CSS"),
			Map.entry("sh", "Bash"),
			Map.entry("bash", "Bash"),
			Map.entry("ps1", "PowerShell"),
			Map.entry("yaml", "YAML"),
			Map.entry("yml", "YAML"),
			Map.entry("json", "JSON")
	);

	private static final Pattern JAVA_SIGNATURE_PATTERN = Pattern.compile(
			"\\b(public|private|protected)\\s+(static\\s+)?(final\\s+)?[\\w<>\\[\\]]+\\s+\\w+\\s*\\(|"
					+ "\\b(String|Integer|Boolean|ArrayList|HashMap|List|Map)\\b|"
					+ "System\\.(out|err)\\.print|@Override\\b|\\.charAt\\(|\\.equals\\("
	);
	private static final Pattern CSHARP_PATTERN = Pattern.compile(
			"\\busing\\s+System;|Console\\.Write(Line)?\\(|\\bnamespace\\s+\\w+|\\bstring\\s+\\w+\\s*[=;]|\\basync\\s+Task\\b"
	);
	private static final Pattern PYTHON_PATTERN = Pattern.compile(
			"(?m)^\\s*(def\\s+\\w+\\s*\\(|class\\s+\\w+.*:|from\\s+\\w+\\s+import\\s+|import\\s+\\w+|elif\\s+.+:|except\\b.*:)|\\b(None|True|False)\\b|\\bprint\\s*\\("
	);

	public String detect(String filename, String code) {
		if (filename != null && filename.contains(".")) {
			String ext = filename.substring(filename.lastIndexOf('.') + 1).trim().toLowerCase(Locale.ROOT);
			String byExt = EXTENSION_MAP.get(ext);
			if (byExt != null) {
				return byExt;
			}
		}

		if (code == null || code.isBlank()) {
			return "Plain Text";
		}

		String trimmed = code.trim();
		if (trimmed.startsWith("<?php")) {
			return "PHP";
		}
		if (trimmed.startsWith("<!DOCTYPE html") || trimmed.startsWith("<html")) {
			return "HTML";
		}
		if (CSHARP_PATTERN.matcher(code).find()) {
			return "C#";
		}
		if (code.contains("public class ") || JAVA_SIGNATURE_PATTERN.matcher(code).find()
				|| (code.contains("package ") && code.contains("import java."))) {
			return "Java";
		}
		if (code.contains("fun main(") || (code.contains("val ") && code.contains("println("))) {
			return "Kotlin";
		}
		if ((code.contains("package main") && code.contains("func ")) || code.contains("fmt.Print")) {
			return "Go";
		}
		if (code.contains("fn main()") || code.contains("let mut ") || code.contains("println!(")) {
			return "Rust";
		}
		if (code.contains("#include <") && (code.contains("std::") || code.contains("cout") || code.contains("vector<"))) {
			return "C++";
		}
		if (code.contains("#include <") && (code.contains("printf(") || code.contains("malloc("))) {
			return "C";
		}
		if (PYTHON_PATTERN.matcher(code).find() && !code.contains(";")) {
			return "Python";
		}
		if (code.contains("interface ") && code.contains(": ") || code.contains(": string") || code.contains(": number")) {
			return "TypeScript";
		}
		if (code.contains("const ") || code.contains("let ") || code.contains("function ") || code.contains("=>") || code.contains("console.log")) {
			return "JavaScript";
		}
		if (code.matches("(?is).*\\bSELECT\\b.*\\bFROM\\b.*") || code.matches("(?is).*\\bCREATE\\s+TABLE\\b.*")) {
			return "SQL";
		}
		if (trimmed.startsWith("#!/bin/bash") || trimmed.startsWith("#!/bin/sh")) {
			return "Bash";
		}
		if (trimmed.startsWith("{") && trimmed.endsWith("}") && trimmed.contains("\":")) {
			return "JSON";
		}

		return "Unknown / Generic";
	}
}
