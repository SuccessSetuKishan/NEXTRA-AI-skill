package com.example.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object CodingDocTypes {
    const val SAVED_CODE = "SAVED_CODE"
    const val CODE_VERSION = "CODE_VERSION"
    const val CODING_PROGRESS = "CODING_PROGRESS"
}

data class CodingTestCase(
    val id: String,
    val label: String,
    val expression: String,
    val expectedOutput: String,
    val isHidden: Boolean = false
)

data class CodingExercise(
    val id: String,
    val title: String,
    val explanation: String,
    val exampleCode: String,
    val prompt: String,
    val languageId: String,
    val starterCode: String,
    val hints: List<String>,
    val solutionCode: String,
    val publicTests: List<CodingTestCase> = emptyList(),
    val hiddenTests: List<CodingTestCase> = emptyList(),
    val difficulty: String = "Beginner",
    val topic: String = "Foundations",
    val homeworkPrompt: String = "",
    val assessmentPrompt: String = ""
) {
    val allTests: List<CodingTestCase> get() = publicTests + hiddenTests
}

data class CodingTestResult(
    val testId: String,
    val label: String,
    val passed: Boolean,
    val actual: String,
    val expected: String,
    val isHidden: Boolean
)

data class CodingRunOutcome(
    val stdout: String = "",
    val stderr: String = "",
    val testResults: List<CodingTestResult> = emptyList(),
    val ranLocally: Boolean = false,
    val statusMessage: String = ""
)

data class SavedCodeItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Untitled Snippet",
    val folderName: String = "My Practice Questions",
    val languageId: String = "javascript",
    val code: String = "",
    val linkedQuestionId: String = "",
    val linkedLessonTitle: String = "",
    val createdEpochMs: Long = System.currentTimeMillis(),
    val updatedEpochMs: Long = System.currentTimeMillis(),
    val latestOutput: String = "",
    val latestError: String = "",
    val testPassedCount: Int = 0,
    val testTotalCount: Int = 0,
    val status: String = "Draft", // Draft | Solved | Needs Review | Project
    val currentVersionNumber: Int = 1,
    val isOfflinePending: Boolean = true,
    val lastSyncedCloudMs: Long = 0L,
    val cloudUpdatedEpochMs: Long = 0L,
    val syncConflict: Boolean = false,
    val cloudCodeSnapshot: String = ""
) {
    fun toJson(maxCodeChars: Int = 18_000): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title.take(120))
        put("folderName", folderName.take(80))
        put("languageId", languageId)
        put("code", code.take(maxCodeChars))
        put("linkedQuestionId", linkedQuestionId.take(100))
        put("linkedLessonTitle", linkedLessonTitle.take(160))
        put("createdEpochMs", createdEpochMs)
        put("updatedEpochMs", updatedEpochMs)
        put("latestOutput", latestOutput.take(2000))
        put("latestError", latestError.take(1000))
        put("testPassedCount", testPassedCount)
        put("testTotalCount", testTotalCount)
        put("status", status)
        put("currentVersionNumber", currentVersionNumber)
        put("isOfflinePending", isOfflinePending)
        put("lastSyncedCloudMs", lastSyncedCloudMs)
        put("cloudUpdatedEpochMs", cloudUpdatedEpochMs)
        put("syncConflict", syncConflict)
        if (cloudCodeSnapshot.isNotEmpty()) {
            put("cloudCodeSnapshot", cloudCodeSnapshot.take(4000))
        }
    }

    companion object {
        fun fromJson(json: String): SavedCodeItem? = runCatching {
            val o = JSONObject(json)
            SavedCodeItem(
                id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                title = o.optString("title", "Untitled Snippet"),
                folderName = o.optString("folderName", "My Practice Questions"),
                languageId = o.optString("languageId", "javascript"),
                code = o.optString("code", ""),
                linkedQuestionId = o.optString("linkedQuestionId", ""),
                linkedLessonTitle = o.optString("linkedLessonTitle", ""),
                createdEpochMs = o.optLong("createdEpochMs", System.currentTimeMillis()),
                updatedEpochMs = o.optLong("updatedEpochMs", System.currentTimeMillis()),
                latestOutput = o.optString("latestOutput", ""),
                latestError = o.optString("latestError", ""),
                testPassedCount = o.optInt("testPassedCount", 0),
                testTotalCount = o.optInt("testTotalCount", 0),
                status = o.optString("status", "Draft"),
                currentVersionNumber = o.optInt("currentVersionNumber", 1).coerceAtLeast(1),
                isOfflinePending = o.optBoolean("isOfflinePending", false),
                lastSyncedCloudMs = o.optLong("lastSyncedCloudMs", 0L),
                cloudUpdatedEpochMs = o.optLong("cloudUpdatedEpochMs", 0L),
                syncConflict = o.optBoolean("syncConflict", false),
                cloudCodeSnapshot = o.optString("cloudCodeSnapshot", "")
            )
        }.getOrNull()
    }
}

data class CodeVersionEntry(
    val versionId: String = UUID.randomUUID().toString(),
    val savedCodeId: String,
    val versionNumber: Int,
    val code: String,
    val note: String = "Manual save",
    val createdEpochMs: Long = System.currentTimeMillis(),
    val outputSnapshot: String = ""
) {
    fun toJson(maxCodeChars: Int = 18_000): JSONObject = JSONObject().apply {
        put("versionId", versionId)
        put("savedCodeId", savedCodeId)
        put("versionNumber", versionNumber)
        put("code", code.take(maxCodeChars))
        put("note", note.take(160))
        put("createdEpochMs", createdEpochMs)
        put("outputSnapshot", outputSnapshot.take(1000))
    }

    companion object {
        fun fromJson(json: String): CodeVersionEntry? = runCatching {
            val o = JSONObject(json)
            val savedId = o.optString("savedCodeId")
            if (savedId.isBlank()) return@runCatching null
            CodeVersionEntry(
                versionId = o.optString("versionId").ifBlank { UUID.randomUUID().toString() },
                savedCodeId = savedId,
                versionNumber = o.optInt("versionNumber", 1).coerceAtLeast(1),
                code = o.optString("code", ""),
                note = o.optString("note", "Saved version"),
                createdEpochMs = o.optLong("createdEpochMs", System.currentTimeMillis()),
                outputSnapshot = o.optString("outputSnapshot", "")
            )
        }.getOrNull()
    }
}

enum class DiffLineType { SAME, ADDED, REMOVED }

data class CodeDiffLine(
    val type: DiffLineType,
    val oldLineNo: Int?,
    val newLineNo: Int?,
    val text: String
)

data class CodingProgressSummary(
    val solvedCount: Int = 0,
    val attemptedCount: Int = 0,
    val passedCount: Int = 0,
    val failedCount: Int = 0,
    val testsPassedTotal: Int = 0,
    val languagesUsed: List<String> = emptyList(),
    val completedTopics: List<String> = emptyList(),
    val weakTopics: List<String> = emptyList(),
    val totalMinutesSpent: Int = 0
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("solvedCount", solvedCount)
        put("attemptedCount", attemptedCount)
        put("passedCount", passedCount)
        put("failedCount", failedCount)
        put("testsPassedTotal", testsPassedTotal)
        put("languagesUsed", JSONArray(languagesUsed.distinct().take(24)))
        put("completedTopics", JSONArray(completedTopics.distinct().take(40)))
        put("weakTopics", JSONArray(weakTopics.distinct().take(40)))
        put("totalMinutesSpent", totalMinutesSpent)
    }

    companion object {
        fun fromJson(json: String): CodingProgressSummary = runCatching {
            val o = JSONObject(json)
            fun arr(key: String): List<String> {
                val a = o.optJSONArray(key) ?: return emptyList()
                return (0 until a.length()).mapNotNull { a.optString(it).takeIf { s -> s.isNotBlank() } }
            }
            CodingProgressSummary(
                solvedCount = o.optInt("solvedCount", 0),
                attemptedCount = o.optInt("attemptedCount", 0),
                passedCount = o.optInt("passedCount", 0),
                failedCount = o.optInt("failedCount", 0),
                testsPassedTotal = o.optInt("testsPassedTotal", 0),
                languagesUsed = arr("languagesUsed"),
                completedTopics = arr("completedTopics"),
                weakTopics = arr("weakTopics"),
                totalMinutesSpent = o.optInt("totalMinutesSpent", 0)
            )
        }.getOrDefault(CodingProgressSummary())
    }
}

object CodingPracticeCatalog {
    val defaultFolders = listOf(
        "My Practice Questions",
        "My Web Projects",
        "My Python Projects",
        "My Java Projects",
        "My Android Projects",
        "My SQL & Data"
    )

    val savedStatusOptions = listOf("Draft", "Solved", "Needs Review", "Project")

    val guidedLessons: List<CodingExercise> = listOf(
        CodingExercise(
            id = "js_sum_function",
            title = "JavaScript: Sum Two Numbers",
            explanation = "Functions let you reuse logic safely. Define `add(a, b)` to take two numeric parameters and return their sum using the `return` keyword.",
            exampleCode = "function multiply(a, b) {\n  return a * b;\n}\nconsole.log(multiply(3, 4)); // 12",
            prompt = "Write a function `add(a, b)` that returns the sum of `a` and `b`. Log `add(5, 7)` to see live output.",
            languageId = "javascript",
            starterCode = "function add(a, b) {\n  // Write your return statement here\n  \n}\n\nconsole.log(add(5, 7));\n",
            hints = listOf(
                "Use the `+` operator inside the function body.",
                "Remember to `return` the computed result instead of only logging it."
            ),
            solutionCode = "function add(a, b) {\n  return a + b;\n}\n\nconsole.log(add(5, 7));\n",
            publicTests = listOf(
                CodingTestCase("t1", "add(2, 3) == 5", "add(2, 3)", "5"),
                CodingTestCase("t2", "add(10, -4) == 6", "add(10, -4)", "6")
            ),
            hiddenTests = listOf(
                CodingTestCase("h1", "Hidden large sum", "add(125, 375)", "500", isHidden = true),
                CodingTestCase("h2", "Hidden zero check", "add(0, 0)", "0", isHidden = true)
            ),
            difficulty = "Beginner",
            topic = "Functions",
            homeworkPrompt = "Extend your function to `addThree(a, b, c)` and test with negative numbers.",
            assessmentPrompt = "Write `average(a, b)` returning `(a + b) / 2` and explain operator precedence."
        ),
        CodingExercise(
            id = "js_reverse_string",
            title = "JavaScript: Reverse a String",
            explanation = "Strings in JavaScript are immutable. You can split a string into an array of characters, reverse the array, and join it back together.",
            exampleCode = "const letters = \"hi\".split(\"\");\nconsole.log(letters.join(\"-\")); // h-i",
            prompt = "Implement `reverseText(str)` so it returns the characters of `str` in reverse order.",
            languageId = "javascript",
            starterCode = "function reverseText(str) {\n  // Return reversed string\n  return \"\";\n}\n\nconsole.log(reverseText(\"nextra\"));\n",
            hints = listOf(
                "Convert the string to an array using `str.split('')`.",
                "Chain `.reverse().join('')` to build the reversed string."
            ),
            solutionCode = "function reverseText(str) {\n  return str.split(\"\").reverse().join(\"\");\n}\n\nconsole.log(reverseText(\"nextra\"));\n",
            publicTests = listOf(
                CodingTestCase("t1", "reverseText('hello')", "reverseText('hello')", "olleh"),
                CodingTestCase("t2", "reverseText('abc')", "reverseText('abc')", "cba")
            ),
            hiddenTests = listOf(
                CodingTestCase("h1", "Hidden empty string", "reverseText('')", "", isHidden = true),
                CodingTestCase("h2", "Hidden palindrome", "reverseText('level')", "level", isHidden = true)
            ),
            difficulty = "Beginner",
            topic = "Strings",
            homeworkPrompt = "Write `isPalindrome(str)` using your `reverseText` function.",
            assessmentPrompt = "How would you reverse a string using a `for` loop without calling `.reverse()`?"
        ),
        CodingExercise(
            id = "js_even_filter",
            title = "JavaScript: Filter Even Numbers",
            explanation = "The modulo operator `%` returns the remainder of division. A number is even when `n % 2 === 0`. Use `.filter(...)` to select matching elements.",
            exampleCode = "const nums = [1, 2, 3, 4];\nconsole.log(nums.filter(n => n > 2)); // [3,4]",
            prompt = "Write `getEvens(arr)` returning a JSON-friendly array of only the even numbers from `arr`.",
            languageId = "javascript",
            starterCode = "function getEvens(arr) {\n  // Filter numbers divisible by 2\n  return [];\n}\n\nconsole.log(JSON.stringify(getEvens([1, 2, 3, 4, 5, 6])));\n",
            hints = listOf(
                "Use `arr.filter(n => n % 2 === 0)`.",
                "Test with empty arrays and negative even numbers like `-4`."
            ),
            solutionCode = "function getEvens(arr) {\n  return arr.filter(n => n % 2 === 0);\n}\n\nconsole.log(JSON.stringify(getEvens([1, 2, 3, 4, 5, 6])));\n",
            publicTests = listOf(
                CodingTestCase("t1", "Even subset", "JSON.stringify(getEvens([1,2,3,4,5,6]))", "[2,4,6]"),
                CodingTestCase("t2", "No evens", "JSON.stringify(getEvens([1,3,5]))", "[]")
            ),
            hiddenTests = listOf(
                CodingTestCase("h1", "Hidden negative numbers", "JSON.stringify(getEvens([-4,-3,0,7,8]))", "[-4,0,8]", isHidden = true)
            ),
            difficulty = "Intermediate",
            topic = "Arrays & Loops",
            homeworkPrompt = "Modify the solution to return the sum of all even numbers using `.reduce()`.",
            assessmentPrompt = "Explain the difference between `map()` and `filter()` in your own words."
        ),
        CodingExercise(
            id = "py_factorial",
            title = "Python: Factorial Calculator",
            explanation = "The factorial of `n` (written `n!`) is the product of all positive integers up to `n`. Note: remote execution sandbox is required to run Python on-device; syntax checks & AI feedback work immediately.",
            exampleCode = "total = 0\nfor i in range(1, 5):\n    total += i\nprint(total)  # 10",
            prompt = "Write a Python function `factorial(n)` that returns `n!` for non-negative integers.",
            languageId = "python",
            starterCode = "def factorial(n: int) -> int:\n    result = 1\n    # Loop from 1 to n and multiply\n    return result\n\nprint(factorial(5))\n",
            hints = listOf(
                "Use `for i in range(1, n + 1):`.",
                "Multiply `result *= i` inside the loop, and handle `n == 0` returning `1`."
            ),
            solutionCode = "def factorial(n: int) -> int:\n    if n < 0:\n        raise ValueError(\"n must be non-negative\")\n    result = 1\n    for i in range(1, n + 1):\n        result *= i\n    return result\n\nprint(factorial(5))\n",
            publicTests = listOf(
                CodingTestCase("t1", "factorial(0) == 1", "factorial(0)", "1"),
                CodingTestCase("t2", "factorial(5) == 120", "factorial(5)", "120")
            ),
            difficulty = "Beginner",
            topic = "Loops & Functions",
            homeworkPrompt = "Rewrite `factorial(n)` recursively with a base case for `n <= 1`.",
            assessmentPrompt = "What happens if someone passes a negative integer without validation?"
        ),
        CodingExercise(
            id = "html_profile_card",
            title = "HTML/CSS: Clean Profile Card",
            explanation = "Semantic HTML plus clean CSS padding, border radius, and typography produces readable cards. This runs live in the sandboxed WebView preview.",
            exampleCode = "<div class=\"card\">\n  <h2>Hello World</h2>\n</div>",
            prompt = "Create a centered card containing a heading (`<h1>`), a short bio (`<p>`), and a styled button (`<button>`).",
            languageId = "html",
            starterCode = "<!DOCTYPE html>\n<html>\n<head>\n  <style>\n    body { font-family: sans-serif; background: #0f172a; color: #f8fafc; padding: 24px; }\n    .card { background: #1e293b; border-radius: 14px; padding: 20px; max-width: 320px; }\n  </style>\n</head>\n<body>\n  <div class=\"card\">\n    <!-- Add heading, bio paragraph, and button -->\n    \n  </div>\n</body>\n</html>\n",
            hints = listOf(
                "Add an `<h1>` for the name and a `<p>` for the short description.",
                "Style the `<button>` with `padding`, `border-radius`, and a readable background color."
            ),
            solutionCode = "<!DOCTYPE html>\n<html>\n<head>\n  <style>\n    body { font-family: sans-serif; background: #0f172a; color: #f8fafc; padding: 24px; }\n    .card { background: #1e293b; border-radius: 14px; padding: 20px; max-width: 320px; }\n    button { background: #38bdf8; color: #0f172a; border: none; border-radius: 8px; padding: 10px 16px; font-weight: bold; }\n  </style>\n</head>\n<body>\n  <div class=\"card\">\n    <h1>Alex Rivera</h1>\n    <p>Learning web development step by step with NEXTRA SKILL.</p>\n    <button type=\"button\">View Projects</button>\n  </div>\n</body>\n</html>\n",
            difficulty = "Beginner",
            topic = "HTML & CSS",
            homeworkPrompt = "Add a hover color change to the button using `:hover`.",
            assessmentPrompt = "Why is semantic markup (`<h1>`, `<p>`, `<button>`) better than using only `<div>` tags?"
        ),
        CodingExercise(
            id = "java_even_odd",
            title = "Java: Check Even or Odd",
            explanation = "In Java, every program lives inside a class. Use the modulo operator `%` to check whether a number is divisible by 2.",
            exampleCode = "public class Demo {\n    public static void main(String[] args) {\n        System.out.println(10 % 2 == 0);\n    }\n}",
            prompt = "Write a static method `isEven(int n)` that returns `true` for even integers and `false` for odd integers.",
            languageId = "java",
            starterCode = "public class Main {\n    public static boolean isEven(int n) {\n        // Return true if n is divisible by 2\n        return false;\n    }\n\n    public static void main(String[] args) {\n        System.out.println(isEven(8));\n    }\n}\n",
            hints = listOf(
                "Check `n % 2 == 0`.",
                "Negative even numbers like `-4` should also return `true`."
            ),
            solutionCode = "public class Main {\n    public static boolean isEven(int n) {\n        return n % 2 == 0;\n    }\n\n    public static void main(String[] args) {\n        System.out.println(isEven(8));\n    }\n}\n",
            difficulty = "Beginner",
            topic = "Conditionals",
            homeworkPrompt = "Write `classifyNumber(int n)` returning \"Positive\", \"Negative\", or \"Zero\".",
            assessmentPrompt = "Why does Java require a `main(String[] args)` method to start a standalone app?"
        ),
        CodingExercise(
            id = "kotlin_greeting",
            title = "Kotlin: Safe Greeting Function",
            explanation = "Kotlin prevents null pointer crashes using nullable types (`String?`) and the Elvis operator (`?:`).",
            exampleCode = "fun displayName(name: String?): String = name ?: \"Guest\"",
            prompt = "Write `greet(name: String?)` that returns `\"Hello, <name>!\"` or `\"Hello, Learner!\"` when `name` is null or blank.",
            languageId = "kotlin",
            starterCode = "fun greet(name: String?): String {\n    // Handle null or blank names safely\n    return \"Hello, Learner!\"\n}\n\nfun main() {\n    println(greet(\"Priya\"))\n    println(greet(null))\n}\n",
            hints = listOf(
                "Use `val safe = name?.trim()?.takeIf { it.isNotEmpty() } ?: \"Learner\"`.",
                "Return `\"Hello, \$safe!\"` using Kotlin string interpolation."
            ),
            solutionCode = "fun greet(name: String?): String {\n    val safe = name?.trim()?.takeIf { it.isNotEmpty() } ?: \"Learner\"\n    return \"Hello, \$safe!\"\n}\n\nfun main() {\n    println(greet(\"Priya\"))\n    println(greet(null))\n}\n",
            difficulty = "Beginner",
            topic = "Null Safety",
            homeworkPrompt = "Add an optional `greetingWord: String = \"Hello\"` default parameter.",
            assessmentPrompt = "What is the difference between `?.` and `!!` in Kotlin?"
        ),
        CodingExercise(
            id = "sql_top_students",
            title = "SQL: Query Top Scoring Students",
            explanation = "SQL queries filter rows with `WHERE`, sort results with `ORDER BY`, and cap output rows with `LIMIT`.",
            exampleCode = "SELECT name, score FROM students WHERE score >= 80 ORDER BY score DESC;",
            prompt = "Select `name` and `score` from `students` where `score >= 75`, ordered highest score first, limited to top 5.",
            languageId = "sql",
            starterCode = "SELECT name, score\nFROM students\n-- Add WHERE, ORDER BY, and LIMIT\n;\n",
            hints = listOf(
                "Use `WHERE score >= 75` to filter passing high scorers.",
                "Finish with `ORDER BY score DESC LIMIT 5;`."
            ),
            solutionCode = "SELECT name, score\nFROM students\nWHERE score >= 75\nORDER BY score DESC\nLIMIT 5;\n",
            difficulty = "Beginner",
            topic = "SELECT & Filtering",
            homeworkPrompt = "Modify the query to also calculate `AVG(score)` grouped by `grade`.",
            assessmentPrompt = "Explain why parameterized queries prevent SQL injection."
        )
    )

    fun folderForLanguage(languageId: String): String = when (languageId.lowercase()) {
        "python" -> "My Python Projects"
        "java" -> "My Java Projects"
        "html", "css", "javascript", "typescript" -> "My Web Projects"
        "kotlin" -> "My Android Projects"
        "sql" -> "My SQL & Data"
        else -> "My Practice Questions"
    }
}

object CodingEditorUtils {
    private val FENCED_CODE_REGEX = Regex("```([a-zA-Z0-9+#_-]*)\\s*\\n([\\s\\S]*?)```")

    fun normalizeLanguageId(raw: String): String = when (raw.trim().lowercase()) {
        "js", "node", "javascript" -> "javascript"
        "ts", "typescript" -> "typescript"
        "py", "python", "python3" -> "python"
        "kt", "kotlin" -> "kotlin"
        "cpp", "c++", "cc" -> "cpp"
        "cs", "c#", "csharp" -> "csharp"
        "htm", "html" -> "html"
        "css" -> "css"
        "java" -> "java"
        "c" -> "c"
        "sql" -> "sql"
        "json" -> "json"
        "xml" -> "xml"
        "php" -> "php"
        "go", "golang" -> "go"
        "rust", "rs" -> "rust"
        "dart" -> "dart"
        else -> "javascript"
    }

    fun detectExerciseFromText(text: String, subjectHint: String = "Coding"): CodingExercise? {
        val match = FENCED_CODE_REGEX.find(text)
        val hasCodingPrompt = listOf(
            "write a function", "write a program", "coding exercise", "practice question",
            "implement ", "fix the bug", "console.log", "def ", "function ", "class "
        ).any { text.contains(it, ignoreCase = true) }

        if (match == null && !hasCodingPrompt) return null

        val lang = match?.groupValues?.getOrNull(1)?.let { if (it.isNotBlank()) normalizeLanguageId(it) else "javascript" }
            ?: inferLanguageFromText(text)
        val code = match?.groupValues?.getOrNull(2)?.trimEnd().orEmpty()
        val id = "ai_${text.hashCode().toUInt()}"
        val shortPrompt = text.lineSequence().firstOrNull { it.trim().isNotEmpty() }?.take(180)
            ?: "Practice coding exercise"
        return CodingExercise(
            id = id,
            title = "Practice Exercise ($subjectHint)",
            explanation = "Interactive editor linked directly to the lesson above. Edit, check syntax, save versions, or ask for AI Teacher feedback.",
            exampleCode = code,
            prompt = shortPrompt,
            languageId = lang,
            starterCode = code.ifBlank { defaultStarterFor(lang) },
            hints = listOf("Read the question above carefully and test with simple sample inputs."),
            solutionCode = "",
            topic = subjectHint
        )
    }

    private fun inferLanguageFromText(text: String): String = when {
        text.contains("python", true) || text.contains("def ", true) -> "python"
        text.contains("kotlin", true) || text.contains("fun main", true) -> "kotlin"
        text.contains("java", true) || text.contains("public static void", true) -> "java"
        text.contains("html", true) || text.contains("<div", true) -> "html"
        text.contains("sql", true) || text.contains("select ", true) -> "sql"
        text.contains("c++", true) || text.contains("#include", true) -> "cpp"
        else -> "javascript"
    }

    fun defaultStarterFor(languageId: String): String = when (languageId) {
        "python" -> "def solve():\n    print(\"Hello from Python\")\n\nsolve()\n"
        "java" -> "public class Main {\n    public static void main(String[] args) {\n        System.out.println(\"Hello from Java\");\n    }\n}\n"
        "kotlin" -> "fun main() {\n    println(\"Hello from Kotlin\")\n}\n"
        "html" -> "<!DOCTYPE html>\n<html>\n<body>\n  <h2>Hello Web!</h2>\n</body>\n</html>\n"
        "sql" -> "SELECT * FROM students WHERE score >= 80;\n"
        else -> "function solve() {\n  return \"Hello World\";\n}\n\nconsole.log(solve());\n"
    }

    fun autoIndentAfterNewline(previousLine: String): String {
        val leadingSpaces = previousLine.takeWhile { it == ' ' || it == '\t' }
        val trimmed = previousLine.trimEnd()
        val extra = if (trimmed.endsWith("{") || trimmed.endsWith(":") || trimmed.endsWith("(")) "  " else ""
        return leadingSpaces + extra
    }

    fun autoFormatBasic(code: String, languageId: String): String {
        val lines = code.replace("\r\n", "\n").split("\n")
        if (languageId == "python") {
            return lines.joinToString("\n") { it.trimEnd() }
        }
        var indent = 0
        val out = mutableListOf<String>()
        for (raw in lines) {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) {
                out.add("")
                continue
            }
            if (trimmed.startsWith("}") || trimmed.startsWith("]") || trimmed.startsWith(")")) {
                indent = (indent - 1).coerceAtLeast(0)
            }
            out.add("  ".repeat(indent) + trimmed)
            val opens = trimmed.count { it == '{' }
            val closes = trimmed.count { it == '}' }
            indent = (indent + opens - closes).coerceAtLeast(0)
        }
        return out.joinToString("\n")
    }

    fun suggestionsFor(languageId: String, prefix: String = ""): List<String> {
        val pool = when (languageId) {
            "python" -> listOf("def ", "return ", "for ", "while ", "if ", "elif ", "else:", "print(", "import ", "class ", "len(", "range(")
            "java" -> listOf("public ", "private ", "class ", "static ", "void ", "int ", "String ", "return ", "System.out.println(", "for ", "if ")
            "kotlin" -> listOf("fun ", "val ", "var ", "class ", "data class ", "return ", "println(", "when ", "if ", "listOf(")
            "html" -> listOf("<div></div>", "<h1></h1>", "<p></p>", "<button></button>", "<style></style>", "<script></script>", "class=\"\"")
            "css" -> listOf("display: flex;", "padding: 16px;", "border-radius: 12px;", "color: ", "background: ", "font-size: 16px;")
            "sql" -> listOf("SELECT ", "FROM ", "WHERE ", "ORDER BY ", "GROUP BY ", "INNER JOIN ", "COUNT(*)", "LIMIT ")
            else -> listOf("function ", "const ", "let ", "return ", "console.log(", "for ", "if ", "else ", "JSON.stringify(", ".filter(", ".map(")
        }
        val clean = prefix.trim().lowercase()
        return if (clean.isEmpty()) pool.take(8)
        else pool.filter { it.lowercase().contains(clean) }.ifEmpty { pool.take(6) }.take(8)
    }

    fun computeSimpleDiff(oldCode: String, newCode: String): List<CodeDiffLine> {
        val oldLines = oldCode.replace("\r\n", "\n").split("\n")
        val newLines = newCode.replace("\r\n", "\n").split("\n")
        val result = mutableListOf<CodeDiffLine>()
        val maxLen = maxOf(oldLines.size, newLines.size)
        for (i in 0 until maxLen) {
            val o = oldLines.getOrNull(i)
            val n = newLines.getOrNull(i)
            when {
                o == n && o != null -> result.add(CodeDiffLine(DiffLineType.SAME, i + 1, i + 1, o))
                else -> {
                    if (o != null) result.add(CodeDiffLine(DiffLineType.REMOVED, i + 1, null, o))
                    if (n != null) result.add(CodeDiffLine(DiffLineType.ADDED, null, i + 1, n))
                }
            }
        }
        return result
    }

    fun hasSyncConflict(localUpdatedMs: Long, lastSyncedCloudMs: Long, cloudUpdatedMs: Long): Boolean {
        if (lastSyncedCloudMs <= 0L || cloudUpdatedMs <= 0L) return false
        return localUpdatedMs > lastSyncedCloudMs && cloudUpdatedMs > lastSyncedCloudMs
    }

    /**
     * Generates a self-contained HTML test harness for JavaScript exercises executed inside
     * the originless sandboxed WebView. Emits structured JSON results over console.log.
     */
    fun buildJsTestHarness(userCode: String, tests: List<CodingTestCase>): String {
        val testsJson = JSONArray().apply {
            tests.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id)
                    put("label", t.label)
                    put("expr", t.expression)
                    put("expected", t.expectedOutput)
                    put("isHidden", t.isHidden)
                })
            }
        }.toString()

        val safeUserCode = userCode.replace("</script", "<\\/script")
        return """
            <!DOCTYPE html>
            <html>
            <head><meta charset="utf-8"><style>
              body { font-family: monospace; background: #0f172a; color: #e2e8f0; padding: 12px; font-size: 13px; }
              .pass { color: #34d399; }
              .fail { color: #f87171; }
            </style></head>
            <body>
              <div id="log"></div>
              <script>
                (function() {
                  const _origLog = console.log;
                  const _logs = [];
                  console.log = function() {
                    const msg = Array.from(arguments).map(a => typeof a === 'object' ? JSON.stringify(a) : String(a)).join(' ');
                    _logs.push(msg);
                    _origLog.call(console, '__NEXTRA_STDOUT__:' + msg);
                  };
                  try {
                    $safeUserCode
                  } catch (e) {
                    _origLog.call(console, '__NEXTRA_STDERR__:' + (e && e.message ? e.message : String(e)));
                    return;
                  }
                  const tests = $testsJson;
                  const results = [];
                  for (const t of tests) {
                    try {
                      const actualVal = eval(t.expr);
                      const actualStr = String(actualVal);
                      const passed = actualStr.trim() === String(t.expected).trim();
                      results.push({ id: t.id, label: t.label, passed, actual: actualStr, expected: t.expected, isHidden: t.isHidden });
                    } catch (e) {
                      results.push({ id: t.id, label: t.label, passed: false, actual: 'Error: ' + (e.message || String(e)), expected: t.expected, isHidden: t.isHidden });
                    }
                  }
                  _origLog.call(console, '__NEXTRA_TESTS__:' + JSON.stringify(results));
                  const el = document.getElementById('log');
                  el.innerHTML = '<div><b>Output:</b><br>' + (_logs.length ? _logs.map(l => l.replace(/</g,'&lt;')).join('<br>') : '(no output)') + '</div>' +
                    (results.length ? '<br><div><b>Tests:</b><br>' + results.map(r => '<div class="' + (r.passed ? 'pass' : 'fail') + '">' + (r.passed ? 'PASS' : 'FAIL') + ' - ' + (r.isHidden ? 'Hidden test' : r.label) + '</div>').join('') + '</div>' : '');
                })();
              </script>
            </body>
            </html>
        """.trimIndent()
    }
}
