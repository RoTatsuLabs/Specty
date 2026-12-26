package com.rotatsulabs.specty.dev

/** One record of the log: its first line split into parts, with any following lines (a stack trace) kept in [message]. */
data class LogEntry(val time: String, val thread: String, val level: Char, val tag: String, val message: String, val raw: String) {
    companion object {
        private val HEAD = Regex("""^\d{4}-\d{2}-\d{2} (\d{2}:\d{2}:\d{2}\.\d{3})(?: \[(.*?)])? ([DIWE])/([^:]+): (.*)$""")

        /** Splits [text] into entries, oldest first. Lines before the first record are dropped. */
        fun parse(text: String): List<LogEntry> {
            val out = ArrayList<LogEntry>()
            var head: MatchResult? = null
            val lines = ArrayList<String>()
            fun close() {
                val match = head ?: return
                val (time, thread, level, tag, first) = match.destructured
                val rest = lines.drop(1).dropLastWhile { it.isEmpty() }
                out += LogEntry(time, thread, level.first(), tag, (listOf(first) + rest).joinToString("\n"), (listOf(lines.first()) + rest).joinToString("\n"))
            }
            for (line in text.lineSequence()) {
                val match = HEAD.find(line)
                if (match != null) {
                    close()
                    head = match
                    lines.clear()
                }
                if (head != null) lines += line
            }
            close()
            return out
        }
    }
}
