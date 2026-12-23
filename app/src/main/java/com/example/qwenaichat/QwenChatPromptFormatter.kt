package com.example.qwenaichat

/** Builds the Qwen2.5 chat-template prompt from locally stored conversation turns. */
object QwenChatPromptFormatter {
    private const val MAX_HISTORY_MESSAGES = 8
    private const val MAX_MESSAGE_CHARS = 700
    private const val MAX_TOTAL_CHARS = 2_600

    fun format(history: List<StoredMessage>, question: String): String {
        require(question.isNotBlank()) { "Question cannot be blank." }
        val turns = history.asSequence()
            .filter { it.role == "user" || it.role == "assistant" }
            .takeLast(MAX_HISTORY_MESSAGES)
            .map { it.role to it.content.takeLast(MAX_MESSAGE_CHARS) }
            .toMutableList()
        turns += "user" to question.takeLast(MAX_MESSAGE_CHARS)

        val system = "You are Qwen, a helpful assistant. Reply in the language used by the user. Be clear, accurate, and concise."
        val builder = StringBuilder()
        builder.append("<|im_start|>system\n").append(system).append("<|im_end|>\n")
        for ((role, content) in turns) {
            builder.append("<|im_start|>").append(role).append('\n')
                .append(content).append("<|im_end|>\n")
        }
        builder.append("<|im_start|>assistant\n")
        if (builder.length > MAX_TOTAL_CHARS) {
            // Keep the system instruction and newest turns when a long conversation grows.
            val suffix = builder.substring(builder.length - MAX_TOTAL_CHARS)
            return "<|im_start|>system\n$system<|im_end|>\n" + suffix.substringAfter("<|im_start|>", suffix)
        }
        return builder.toString()
    }
}
