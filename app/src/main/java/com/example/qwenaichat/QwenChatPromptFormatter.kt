package com.example.qwenaichat

/** Builds a Qwen2.5 chat-template prompt from locally stored conversation turns. */
object QwenChatPromptFormatter {
    private const val MAX_HISTORY_MESSAGES = 8
    private const val MAX_MESSAGE_CHARS = 700
    private const val MAX_TOTAL_CHARS = 2_600

    fun format(history: List<StoredMessage>, question: String): String {
        require(question.isNotBlank()) { "Question cannot be blank." }
        val currentQuestion = question.takeLast(MAX_MESSAGE_CHARS)
        val turns = history
            .filter { it.role == "user" || it.role == "assistant" }
            .takeLast(MAX_HISTORY_MESSAGES)
            .map { it.role to it.content.takeLast(MAX_MESSAGE_CHARS) }
            .toMutableList()
        var usedChars = currentQuestion.length
        while (turns.isNotEmpty() && usedChars + turns.sumOf { it.second.length } > MAX_TOTAL_CHARS) {
            turns.removeAt(0)
        }
        val system = "You are Qwen, a helpful assistant. Reply in the language used by the user. Be clear, accurate, and concise."
        return buildString {
            append("<|im_start|>system\n").append(system).append("<|im_end|>\n")
            for ((role, content) in turns) {
                append("<|im_start|>").append(role).append('\n')
                    .append(content).append("<|im_end|>\n")
            }
            append("<|im_start|>user\n").append(currentQuestion).append("<|im_end|>\n")
            append("<|im_start|>assistant\n")
        }
    }
}
