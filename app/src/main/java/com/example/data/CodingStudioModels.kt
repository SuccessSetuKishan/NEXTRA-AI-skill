package com.example.data

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import org.json.JSONArray
import org.json.JSONObject

const val CODING_PROJECT_DOC_TYPE = "CODING_PROJECT"
const val CODING_PROJECT_MAX_CHARS = 24_500

enum class CodingCapability(val label: String) {
    LIVE_RUN("LIVE RUN"),
    SYNTAX_CHECK("SYNTAX CHECK"),
    SANDBOX_REQUIRED("SANDBOX REQUIRED"),
    EDIT("EDIT ONLY")
}

data class CodingLanguageSpec(
    val id: String,
    val name: String,
    val extension: String,
    val capability: CodingCapability,
    val supportsSyntaxCheck: Boolean,
    val runtimeNote: String
)

enum class CodingAiMode(val label: String, val instructionHint: String) {
    EXPLAIN("Explain File", "Explain this file step-by-step in clear beginner-friendly language."),
    REVIEW("Code Review", "Review this code for bugs, security risks, readability, and performance."),
    DEBUG("Debug & Fix", "Diagnose the error and provide a clean corrected version of this file inside a single fenced code block so the user can review and apply it explicitly."),
    EXERCISE("Practice Task", "Create a practical coding exercise with starter code and hints based on this topic."),
    GENERATE_PROJECT("Generate Source", "Generate clean starter source code for the requested feature. Note honestly that this produces source files only, not a compiled binary.")
}

data class CodingFile(
    val path: String,
    val content: String,
    val languageId: String = CodingCatalog.inferLanguageId(path)
)

data class CodingProject(
    val docId: String = "",
    val name: String,
    val templateId: String = "custom",
    val primaryLanguageId: String = "html",
    val files: List<CodingFile>,
    val updatedEpochMs: Long = System.currentTimeMillis()
) {
    fun toJsonString(): String {
        val root = JSONObject()
        root.put("name", name.take(120))
        root.put("templateId", templateId.take(60))
        root.put("primaryLanguageId", primaryLanguageId.take(40))
        root.put("updatedEpochMs", updatedEpochMs)
        val arr = JSONArray()
        files.forEach { file ->
            val obj = JSONObject()
            obj.put("path", file.path)
            obj.put("content", file.content)
            obj.put("languageId", file.languageId)
            arr.put(obj)
        }
        root.put("files", arr)
        return root.toString()
    }

    fun serializedLength(): Int = toJsonString().length

    companion object {
        fun fromDocument(doc: StudioDocument): CodingProject? {
            if (doc.docType != CODING_PROJECT_DOC_TYPE) return null
            return runCatching {
                val root = JSONObject(doc.content)
                val arr = root.optJSONArray("files") ?: JSONArray()
                val files = buildList {
                    for (i in 0 until arr.length()) {
                        val f = arr.optJSONObject(i) ?: continue
                        val path = f.optString("path").trim()
                        if (path.isNotBlank()) {
                            add(
                                CodingFile(
                                    path = path,
                                    content = f.optString("content"),
                                    languageId = f.optString("languageId").ifBlank { CodingCatalog.inferLanguageId(path) }
                                )
                            )
                        }
                    }
                }
                if (files.isEmpty()) return null
                CodingProject(
                    docId = doc.id,
                    name = root.optString("name").ifBlank { doc.title.ifBlank { "Untitled Project" } },
                    templateId = root.optString("templateId").ifBlank { "custom" },
                    primaryLanguageId = root.optString("primaryLanguageId").ifBlank { files.first().languageId },
                    files = files,
                    updatedEpochMs = root.optLong("updatedEpochMs", doc.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                )
            }.getOrNull()
        }
    }
}

data class CodingDiagnostic(
    val line: Int,
    val severity: String, // ERROR | WARNING | INFO
    val message: String
)

data class ConsoleLogEntry(
    val level: String, // LOG | WARN | ERROR
    val message: String,
    val lineNumber: Int = 0
)

data class CodingTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
    val primaryLanguageId: String,
    val files: List<CodingFile>
)

object CodingCatalog {
    /**
     * Honest 24-language runtime capability matrix.
     * ONLY HTML, CSS, and JavaScript execute locally via the sandboxed originless WebView.
     * All other runtime languages require an isolated server-side Docker/cgroups sandbox.
     */
    val languages: List<CodingLanguageSpec> = listOf(
        CodingLanguageSpec("html", "HTML", "html", CodingCapability.LIVE_RUN, true, "Live preview in hardened sandboxed WebView."),
        CodingLanguageSpec("css", "CSS", "css", CodingCapability.LIVE_RUN, true, "Bundled live inside sandboxed WebView preview."),
        CodingLanguageSpec("javascript", "JavaScript", "js", CodingCapability.LIVE_RUN, true, "Runs live inside originless sandboxed WebView with console capture."),
        CodingLanguageSpec("typescript", "TypeScript", "ts", CodingCapability.SANDBOX_REQUIRED, true, "Edit & bracket check locally. Compilation requires remote sandbox."),
        CodingLanguageSpec("react", "React (JSX)", "jsx", CodingCapability.SANDBOX_REQUIRED, true, "Source editor & AI tutor. Node/bundler sandbox required to compile."),
        CodingLanguageSpec("nextjs", "Next.js (TSX)", "tsx", CodingCapability.SANDBOX_REQUIRED, true, "Source editor & AI tutor. Server build requires remote Node sandbox."),
        CodingLanguageSpec("python", "Python", "py", CodingCapability.SANDBOX_REQUIRED, true, "Edit & syntax checks locally. Never executed in Android process; requires Docker sandbox."),
        CodingLanguageSpec("java", "Java", "java", CodingCapability.SANDBOX_REQUIRED, true, "Edit & brace checks locally. javac/JVM requires remote isolated sandbox."),
        CodingLanguageSpec("kotlin", "Kotlin", "kt", CodingCapability.SANDBOX_REQUIRED, true, "Edit & brace checks locally. kotlinc requires remote isolated sandbox."),
        CodingLanguageSpec("nodejs", "Node.js", "mjs", CodingCapability.SANDBOX_REQUIRED, true, "Backend JS runtime requires remote isolated container."),
        CodingLanguageSpec("php", "PHP", "php", CodingCapability.SANDBOX_REQUIRED, true, "Server-side PHP interpreter requires remote isolated container."),
        CodingLanguageSpec("go", "Go", "go", CodingCapability.SANDBOX_REQUIRED, true, "Go toolchain requires remote isolated sandbox."),
        CodingLanguageSpec("csharp", "C#", "cs", CodingCapability.SANDBOX_REQUIRED, true, ".NET SDK requires remote isolated sandbox."),
        CodingLanguageSpec("ruby", "Ruby", "rb", CodingCapability.SANDBOX_REQUIRED, true, "Ruby interpreter requires remote isolated container."),
        CodingLanguageSpec("c", "C", "c", CodingCapability.SANDBOX_REQUIRED, true, "gcc/clang compilation requires isolated remote container."),
        CodingLanguageSpec("cpp", "C++", "cpp", CodingCapability.SANDBOX_REQUIRED, true, "g++/clang++ compilation requires isolated remote container."),
        CodingLanguageSpec("rust", "Rust", "rs", CodingCapability.SANDBOX_REQUIRED, true, "cargo/rustc requires isolated remote container."),
        CodingLanguageSpec("sql", "SQL", "sql", CodingCapability.SANDBOX_REQUIRED, true, "Edit & quote check locally. Database sandbox required for query execution."),
        CodingLanguageSpec("bash", "Bash", "sh", CodingCapability.SANDBOX_REQUIRED, true, "Shell scripts are never executed on-device; requires isolated container."),
        CodingLanguageSpec("powershell", "PowerShell", "ps1", CodingCapability.SANDBOX_REQUIRED, true, "Requires remote isolated sandbox container."),
        CodingLanguageSpec("json", "JSON", "json", CodingCapability.SYNTAX_CHECK, true, "Real on-device JSON parser validation (line & syntax errors)."),
        CodingLanguageSpec("yaml", "YAML", "yaml", CodingCapability.EDIT, true, "Edit & indentation/tab checks locally."),
        CodingLanguageSpec("xml", "XML", "xml", CodingCapability.SYNTAX_CHECK, true, "On-device tag balance & nesting check."),
        CodingLanguageSpec("dart", "Dart / Flutter", "dart", CodingCapability.SANDBOX_REQUIRED, true, "Edit & brace check locally. Dart/Flutter SDK requires remote sandbox.")
    )

    fun specFor(languageId: String): CodingLanguageSpec =
        languages.firstOrNull { it.id == languageId } ?: languages.first()

    fun inferLanguageId(path: String): String {
        val ext = path.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "html", "htm" -> "html"
            "css" -> "css"
            "js", "cjs" -> "javascript"
            "mjs" -> "nodejs"
            "ts" -> "typescript"
            "jsx" -> "react"
            "tsx" -> "nextjs"
            "py" -> "python"
            "java" -> "java"
            "kt", "kts" -> "kotlin"
            "php" -> "php"
            "go" -> "go"
            "cs" -> "csharp"
            "rb" -> "ruby"
            "c", "h" -> "c"
            "cpp", "cc", "hpp" -> "cpp"
            "rs" -> "rust"
            "sql" -> "sql"
            "sh", "bash" -> "bash"
            "ps1" -> "powershell"
            "json" -> "json"
            "yaml", "yml" -> "yaml"
            "xml" -> "xml"
            "dart" -> "dart"
            else -> "html"
        }
    }

    val starterTemplates: List<CodingTemplate> = listOf(
        CodingTemplate(
            id = "portfolio_web",
            title = "Portfolio Website",
            subtitle = "HTML + CSS + JS (Live WebView Preview)",
            primaryLanguageId = "html",
            files = listOf(
                CodingFile(
                    path = "index.html",
                    content = """<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>My Portfolio</title>
  <link rel="stylesheet" href="styles.css" />
</head>
<body>
  <main class="card">
    <span class="badge">NEXTRA SKILL CODER</span>
    <h1>Hello, I'm Aarav 👋</h1>
    <p>Building clean web & Android experiences step by step.</p>
    <button id="greetBtn">Say Hi</button>
    <p id="status"></p>
  </main>
  <script src="app.js"></script>
</body>
</html>"""
                ),
                CodingFile(
                    path = "styles.css",
                    content = """body {
  margin: 0;
  min-height: 100vh;
  display: grid;
  place-items: center;
  font-family: system-ui, sans-serif;
  background: linear-gradient(135deg, #0b1224, #1e1b4b);
  color: #f8fafc;
}
.card {
  max-width: 340px;
  padding: 24px;
  border-radius: 20px;
  background: rgba(255, 255, 255, 0.08);
  border: 1px solid rgba(56, 189, 248, 0.4);
  text-align: center;
}
.badge {
  font-size: 11px;
  letter-spacing: 1px;
  color: #38bdf8;
  font-weight: 700;
}
button {
  margin-top: 12px;
  padding: 10px 20px;
  border: none;
  border-radius: 12px;
  background: #38bdf8;
  color: #0f172a;
  font-weight: 700;
  cursor: pointer;
}"""
                ),
                CodingFile(
                    path = "app.js",
                    content = """const btn = document.getElementById('greetBtn');
const status = document.getElementById('status');
let clicks = 0;

btn.addEventListener('click', () => {
  clicks += 1;
  status.textContent = 'Nice! Button clicked ' + clicks + ' time(s).';
  console.log('Portfolio greeting count:', clicks);
});"""
                )
            )
        ),
        CodingTemplate(
            id = "calculator_web",
            title = "Interactive Calculator",
            subtitle = "HTML + CSS + JS (Live WebView Preview)",
            primaryLanguageId = "html",
            files = listOf(
                CodingFile(
                    path = "index.html",
                    content = """<!DOCTYPE html>
<html>
<head>
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <link rel="stylesheet" href="calc.css" />
</head>
<body>
  <div class="calc">
    <h2>Quick Adder</h2>
    <input id="a" type="number" placeholder="First number" value="12" />
    <input id="b" type="number" placeholder="Second number" value="8" />
    <div class="ops">
      <button onclick="compute('+')">+</button>
      <button onclick="compute('-')">-</button>
      <button onclick="compute('*')">×</button>
      <button onclick="compute('/')">÷</button>
    </div>
    <p id="result">Result: 20</p>
  </div>
  <script src="calc.js"></script>
</body>
</html>"""
                ),
                CodingFile(
                    path = "calc.css",
                    content = """body { font-family: system-ui, sans-serif; background: #0f172a; color: #fff; padding: 20px; }
.calc { max-width: 300px; margin: auto; padding: 20px; border-radius: 16px; background: #1e293b; }
input { width: 100%; box-sizing: border-box; padding: 10px; margin: 6px 0; border-radius: 8px; border: 1px solid #334155; background: #0f172a; color: #fff; }
.ops { display: grid; grid-template-columns: repeat(4, 1fr); gap: 8px; margin-top: 10px; }
button { padding: 12px; border: none; border-radius: 8px; background: #6366f1; color: #fff; font-size: 16px; font-weight: bold; }
#result { margin-top: 14px; font-size: 18px; color: #22d3ee; font-weight: bold; }"""
                ),
                CodingFile(
                    path = "calc.js",
                    content = """function compute(op) {
  const a = Number(document.getElementById('a').value);
  const b = Number(document.getElementById('b').value);
  let out = 0;
  if (op === '+') out = a + b;
  else if (op === '-') out = a - b;
  else if (op === '*') out = a * b;
  else if (op === '/') out = b === 0 ? 'Cannot divide by 0' : (a / b).toFixed(2);
  document.getElementById('result').textContent = 'Result: ' + out;
  console.log('Computed:', a, op, b, '=', out);
}"""
                )
            )
        ),
        CodingTemplate(
            id = "python_basics",
            title = "Python Basics",
            subtitle = "Source & syntax check (Sandbox required to run)",
            primaryLanguageId = "python",
            files = listOf(
                CodingFile(
                    path = "main.py",
                    content = """def greet(name: str) -> str:
    return f"Hello, {name}! Welcome to Python."

if __name__ == "__main__":
    scores = [84, 91, 78, 95]
    avg = sum(scores) / len(scores)
    print(greet("Learner"))
    print(f"Average score: {avg:.1f}")
"""
                ),
                CodingFile(
                    path = "data.json",
                    content = """{
  "course": "Python Fundamentals",
  "modules": ["Variables", "Loops", "Functions", "Lists"]
}"""
                )
            )
        ),
        CodingTemplate(
            id = "kotlin_starter",
            title = "Kotlin Starter",
            subtitle = "Source & brace check (Sandbox required to compile)",
            primaryLanguageId = "kotlin",
            files = listOf(
                CodingFile(
                    path = "Main.kt",
                    content = """data class Learner(val name: String, val streakDays: Int)

fun main() {
    val learner = Learner(name = "Priya", streakDays = 14)
    println("Hello, ${'$'}{learner.name}! Current streak: ${'$'}{learner.streakDays} days.")
}
"""
                )
            )
        ),
        CodingTemplate(
            id = "java_starter",
            title = "Java Starter",
            subtitle = "Source & brace check (Sandbox required to compile)",
            primaryLanguageId = "java",
            files = listOf(
                CodingFile(
                    path = "Main.java",
                    content = """public class Main {
    public static void main(String[] args) {
        String topic = "Object-Oriented Programming";
        System.out.println("Studying: " + topic);
    }
}
"""
                )
            )
        ),
        CodingTemplate(
            id = "sql_schema",
            title = "SQL Schema",
            subtitle = "Database design starter (Sandbox required to run)",
            primaryLanguageId = "sql",
            files = listOf(
                CodingFile(
                    path = "schema.sql",
                    content = """CREATE TABLE students (
  id INTEGER PRIMARY KEY,
  full_name TEXT NOT NULL,
  course TEXT NOT NULL,
  score INTEGER CHECK (score BETWEEN 0 AND 100)
);

SELECT full_name, score
FROM students
WHERE score >= 80
ORDER BY score DESC;
"""
                )
            )
        )
    )

    fun createProjectFromTemplate(template: CodingTemplate): CodingProject = CodingProject(
        docId = "",
        name = template.title,
        templateId = template.id,
        primaryLanguageId = template.primaryLanguageId,
        files = template.files.map { it.copy() },
        updatedEpochMs = System.currentTimeMillis()
    )
}

object CodingPreviewBundler {
    private val localCssRegex = Regex("""<link\s+[^>]*href=["']([^"']+\.css)["'][^>]*>""", RegexOption.IGNORE_CASE)
    private val localJsRegex = Regex("""<script\s+[^>]*src=["']([^"']+\.js)["'][^>]*>\s*</script>""", RegexOption.IGNORE_CASE)

    private fun isSafeLocalRef(ref: String): Boolean {
        val clean = ref.trim()
        if (clean.startsWith("http://", true) || clean.startsWith("https://", true) || clean.startsWith("//")) return false
        if (clean.startsWith("file://", true) || clean.startsWith("content://", true) || clean.startsWith("/")) return false
        if (clean.contains("..") || clean.contains("\\")) return false
        return true
    }

    /**
     * Bundles an HTML file with referenced local `.css` and `.js` project files into a single
     * self-contained HTML payload suitable for originless `loadDataWithBaseURL(null, ...)`.
     * Refuses path traversal (`..`), `file://`, and `content://` references.
     */
    fun bundleHtml(files: List<CodingFile>): String? {
        val htmlFile = files.firstOrNull { it.path.equals("index.html", ignoreCase = true) }
            ?: files.firstOrNull { it.languageId == "html" || it.path.endsWith(".html", ignoreCase = true) }
            ?: return null

        val fileMap = files.associateBy { it.path.replace('\\', '/').trimStart('/').lowercase() }
        var html = htmlFile.content

        html = localCssRegex.replace(html) { match ->
            val ref = match.groupValues[1]
            if (!isSafeLocalRef(ref)) ""
            else {
                val css = fileMap[ref.lowercase()]?.content ?: return@replace ""
                "<style>\n$css\n</style>"
            }
        }

        html = localJsRegex.replace(html) { match ->
            val ref = match.groupValues[1]
            if (!isSafeLocalRef(ref)) ""
            else {
                val js = fileMap[ref.lowercase()]?.content ?: return@replace ""
                "<script>\n$js\n</script>"
            }
        }

        return html
    }
}

object CodingSyntaxHelper {
    /**
     * Real on-device syntax checks:
     * - JSON files: genuine `JSONObject` / `JSONArray` validation.
     * - All code files: balanced `()`, `{}`, `[]`, unclosed quotes, and line numbers.
     * - HTML/XML files: mismatched or unclosed tag checks for common paired tags.
     */
    fun analyze(path: String, languageId: String, content: String): List<CodingDiagnostic> {
        val diagnostics = mutableListOf<CodingDiagnostic>()
        if (content.isBlank()) {
            diagnostics.add(CodingDiagnostic(1, "INFO", "File is empty. Start typing or load a template."))
            return diagnostics
        }

        if (languageId == "json" || path.endsWith(".json", ignoreCase = true)) {
            val trimmed = content.trim()
            try {
                if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONObject(trimmed)
            } catch (e: Exception) {
                val msg = e.message ?: "Invalid JSON syntax."
                val lineGuess = extractLineHint(msg, content)
                diagnostics.add(CodingDiagnostic(lineGuess, "ERROR", "JSON parse error: $msg"))
            }
            return diagnostics
        }

        if (languageId == "yaml" && content.contains('\t')) {
            val tabLine = content.lines().indexOfFirst { it.contains('\t') } + 1
            diagnostics.add(CodingDiagnostic(tabLine.coerceAtLeast(1), "WARNING", "YAML uses spaces instead of tabs for indentation."))
        }

        // Track balanced brackets/braces/parens and quotes outside simple line comments
        val stack = ArrayDeque<Pair<Char, Int>>()
        var line = 1
        var inSingle = false
        var inDouble = false
        var escaped = false
        var i = 0
        while (i < content.length) {
            val ch = content[i]
            val next = content.getOrNull(i + 1)

            if (ch == '\n') {
                line += 1
                escaped = false
                i += 1
                continue
            }

            if (!inSingle && !inDouble) {
                if (ch == '/' && next == '/') {
                    while (i < content.length && content[i] != '\n') i += 1
                    continue
                }
                if (ch == '#' && (languageId == "python" || languageId == "bash" || languageId == "ruby" || languageId == "yaml")) {
                    while (i < content.length && content[i] != '\n') i += 1
                    continue
                }
            }

            if (escaped) {
                escaped = false
                i += 1
                continue
            }

            if ((inSingle || inDouble) && ch == '\\') {
                escaped = true
                i += 1
                continue
            }

            if (ch == '"' && !inSingle) {
                inDouble = !inDouble
            } else if (ch == '\'' && !inDouble && languageId != "html") {
                inSingle = !inSingle
            } else if (!inSingle && !inDouble) {
                when (ch) {
                    '(', '{', '[' -> stack.addLast(ch to line)
                    ')', '}', ']' -> {
                        val expected = when (ch) {
                            ')' -> '('
                            '}' -> '{'
                            else -> '['
                        }
                        if (stack.isEmpty()) {
                            diagnostics.add(CodingDiagnostic(line, "ERROR", "Unmatched closing '$ch'."))
                        } else {
                            val top = stack.removeLast()
                            if (top.first != expected) {
                                diagnostics.add(
                                    CodingDiagnostic(line, "ERROR", "Mismatched '$ch' — expected closing for '${top.first}' opened on line ${top.second}.")
                                )
                            }
                        }
                    }
                }
            }
            i += 1
        }

        if (inDouble) diagnostics.add(CodingDiagnostic(line, "ERROR", "Unclosed double quote (\")."))
        if (inSingle) diagnostics.add(CodingDiagnostic(line, "ERROR", "Unclosed single quote (')."))
        stack.forEach { (openCh, openLine) ->
            diagnostics.add(CodingDiagnostic(openLine, "ERROR", "Unclosed '$openCh' opened on line $openLine."))
        }

        if (languageId == "html" || languageId == "xml") {
            checkBalancedTags(content, diagnostics)
        }

        return diagnostics
    }

    private val tagRegex = Regex("""<(/?)([a-zA-Z][a-zA-Z0-9\-]*)(?:\s[^>]*)?(/?)>""")
    private val voidTags = setOf("meta", "link", "input", "br", "hr", "img", "area", "base", "col", "embed", "param", "source", "track", "wbr")

    private fun checkBalancedTags(content: String, diagnostics: MutableList<CodingDiagnostic>) {
        val tagStack = ArrayDeque<Pair<String, Int>>()
        tagRegex.findAll(content).forEach { match ->
            val isClosing = match.groupValues[1] == "/"
            val name = match.groupValues[2].lowercase()
            val isSelfClosing = match.groupValues[3] == "/"
            val lineNum = content.substring(0, match.range.first).count { it == '\n' } + 1
            if (isSelfClosing || name in voidTags) return@forEach
            if (!isClosing) {
                tagStack.addLast(name to lineNum)
            } else {
                val top = tagStack.lastOrNull()
                if (top == null) {
                    diagnostics.add(CodingDiagnostic(lineNum, "WARNING", "Unexpected closing tag </$name>."))
                } else if (top.first == name) {
                    tagStack.removeLast()
                } else {
                    diagnostics.add(CodingDiagnostic(lineNum, "WARNING", "Closing </$name> does not match open <${top.first}> from line ${top.second}."))
                }
            }
        }
        tagStack.forEach { (name, openLine) ->
            diagnostics.add(CodingDiagnostic(openLine, "WARNING", "Unclosed tag <$name> opened on line $openLine."))
        }
    }

    private fun extractLineHint(msg: String, content: String): Int {
        val posMatch = Regex("""character (\d+)""").find(msg)
        val pos = posMatch?.groupValues?.get(1)?.toIntOrNull() ?: return 1
        val safePos = pos.coerceIn(0, content.length)
        return content.substring(0, safePos).count { it == '\n' } + 1
    }

    /**
     * Extracts the first fenced code block from an AI debugging reply so the user
     * can explicitly inspect & approve applying the fix rather than silently overwriting code.
     */
    fun extractProposedCodeBlock(aiResponse: String): String? {
        val regex = Regex("""```[a-zA-Z0-9_\-]*\r?\n([\s\S]*?)```""")
        return regex.find(aiResponse)?.groupValues?.get(1)?.trimEnd()
    }
}

class CodeUndoStack(private val maxHistory: Int = 30) {
    private val undoMap = mutableMapOf<String, ArrayDeque<String>>()
    private val redoMap = mutableMapOf<String, ArrayDeque<String>>()

    fun record(filePath: String, previousContent: String) {
        val stack = undoMap.getOrPut(filePath) { ArrayDeque() }
        if (stack.lastOrNull() == previousContent) return
        stack.addLast(previousContent)
        while (stack.size > maxHistory) stack.removeFirst()
        redoMap[filePath]?.clear()
    }

    fun undo(filePath: String, currentContent: String): String? {
        val stack = undoMap[filePath] ?: return null
        if (stack.isEmpty()) return null
        val prev = stack.removeLast()
        redoMap.getOrPut(filePath) { ArrayDeque() }.addLast(currentContent)
        return prev
    }

    fun redo(filePath: String, currentContent: String): String? {
        val stack = redoMap[filePath] ?: return null
        if (stack.isEmpty()) return null
        val next = stack.removeLast()
        undoMap.getOrPut(filePath) { ArrayDeque() }.addLast(currentContent)
        return next
    }

    fun canUndo(filePath: String): Boolean = !undoMap[filePath].isNullOrEmpty()
    fun canRedo(filePath: String): Boolean = !redoMap[filePath].isNullOrEmpty()
}

class CodeSyntaxHighlighter : VisualTransformation {
    private val keywordColor = Color(0xFF7DD3FC) // sky cyan
    private val stringColor = Color(0xFF86EFAC) // emerald
    private val commentColor = Color(0xFF94A3B8) // muted slate
    private val numberColor = Color(0xFFFCD34D) // amber
    private val tagColor = Color(0xFFC4B5FD) // violet

    private val keywordRegex = Regex(
        """\b(fun|val|var|class|data|object|return|if|else|when|for|while|import|package|def|async|await|const|let|function|public|private|static|void|int|float|double|boolean|true|false|null|None|True|False|SELECT|FROM|WHERE|CREATE|TABLE|INSERT|ORDER|BY|struct|fn|impl|try|catch|throw|export|from|new|this)\b"""
    )
    private val stringRegex = Regex(""""[^"\n]*"|'[^'\n]*'""")
    private val numberRegex = Regex("""\b\d+(?:\.\d+)?\b""")
    private val commentRegex = Regex("""(//[^\n]*|#[^\n]*)""")
    private val tagRegex = Regex("""</?[a-zA-Z][a-zA-Z0-9\-]*""")

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val builder = AnnotatedString.Builder(raw)
        tagRegex.findAll(raw).forEach { m ->
            builder.addStyle(SpanStyle(color = tagColor, fontWeight = FontWeight.SemiBold), m.range.first, m.range.last + 1)
        }
        keywordRegex.findAll(raw).forEach { m ->
            builder.addStyle(SpanStyle(color = keywordColor, fontWeight = FontWeight.SemiBold), m.range.first, m.range.last + 1)
        }
        numberRegex.findAll(raw).forEach { m ->
            builder.addStyle(SpanStyle(color = numberColor), m.range.first, m.range.last + 1)
        }
        stringRegex.findAll(raw).forEach { m ->
            builder.addStyle(SpanStyle(color = stringColor), m.range.first, m.range.last + 1)
        }
        commentRegex.findAll(raw).forEach { m ->
            builder.addStyle(SpanStyle(color = commentColor), m.range.first, m.range.last + 1)
        }
        return TransformedText(builder.toAnnotatedString(), OffsetMapping.Identity)
    }
}
