const fs = require('fs');

const logPath = String.raw`g:\Desktop\neo-cardboard-1.21.1\cardboard-neoforge-1.21.1\compile_current.err`;
const outPath = String.raw`g:\Desktop\neo-cardboard-1.21.1\current_error_summary.txt`;

const log = fs.readFileSync(logPath, 'utf-8');
const rawLines = log.split(/\r?\n/);

// Pre-join obvious wrapped lines to simplify parsing.
const lines = [];
for (let i = 0; i < rawLines.length; i++) {
    let line = rawLines[i];
    if (lines.length === 0) {
        lines.push(line);
        continue;
    }
    const prev = lines[lines.length - 1];
    const endsWithJavaColon = /\.java:$/.test(prev);
    const endsWithError = /错误$/.test(prev);
    const endsWithCuo = /错$/.test(prev);
    const startsWithLineColon = /^\d+[:：]/.test(line);
    const startsWithColonMsg = /^:\s*.+$/.test(line);
    const startsWithWu = /^误[:：]?/.test(line);
    if (endsWithJavaColon && startsWithLineColon) {
        lines[lines.length - 1] += line;
    } else if ((endsWithError && startsWithColonMsg) || (endsWithCuo && startsWithWu)) {
        lines[lines.length - 1] += line;
    } else {
        lines.push(line);
    }
}

// After joining, error lines should look like one of:
// path\File.java:123: 错误: message
// path\File.java:123: 错误
// : message (handled by join)
// path\File.java:123: 错误: message (handled by join)
const errorRe = /^(.*\\([^\\]+\.java)):(\d+):\s*错误[:：]\s*(.+)$/;
const errorsByFile = new Map();

for (const line of lines) {
    const m = line.match(errorRe);
    if (m) {
        const filePath = m[1].trim();
        const lineno = parseInt(m[3], 10);
        const msg = m[4].trim();
        if (!errorsByFile.has(filePath)) errorsByFile.set(filePath, new Map());
        errorsByFile.get(filePath).set(`${lineno}:${msg}`, { lineno, msg });
    }
}

const sorted = [...errorsByFile.entries()]
    .map(([fp, errMap]) => [fp, [...errMap.values()]])
    .sort((a, b) => b[1].length - a[1].length);
const totalErrors = sorted.reduce((sum, [, errs]) => sum + errs.length, 0);

console.log(`Total files with errors: ${sorted.length}`);
console.log(`Total error lines parsed: ${totalErrors}`);
console.log('\nTop 50 files by error count:');
for (const [fp, errs] of sorted.slice(0, 50)) {
    console.log(`${String(errs.length).padStart(4)}  ${fp}`);
}

let out = `Total files with errors: ${sorted.length}\n`;
out += `Total error lines parsed: ${totalErrors}\n\n`;
out += 'Top files by error count:\n';
for (const [fp, errs] of sorted) {
    out += `${String(errs.length).padStart(4)}  ${fp}\n`;
}
out += '\n\nAll errors (first 30 per file):\n';
for (const [fp, errs] of sorted) {
    out += `\n--- ${fp} (${errs.length} errors) ---\n`;
    for (const { lineno, msg } of errs.slice(0, 30)) {
        out += `  ${lineno}: ${msg}\n`;
    }
}

fs.writeFileSync(outPath, out, 'utf-8');
console.log('\nSummary saved to current_error_summary.txt');
