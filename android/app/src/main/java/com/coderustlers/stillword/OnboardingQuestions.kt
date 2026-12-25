package com.coderustlers.stillword

// Screen order and copy ported from iOS 4.1 (6), commit e25126b.
internal data class ReadingQuestion(val id: String, val title: String, val options: List<String>)
internal val readingQuestions = listOf(
    ReadingQuestion("name", "What is your name?", emptyList()),
    ReadingQuestion("socialHours", "What is your average screen time?", listOf("Under 2 hours", "4 hours", "6–8 hours", "8+ hours")),
    ReadingQuestion("goal", "What would you like to focus on?", listOf("Read the Bible more consistently", "Understand Scripture better", "Make more time for prayer", "Spend less time distracted")),
    ReadingQuestion("frequency", "How often do you read the Bible?", listOf("I’m just getting started", "Every now and then", "A few days a week", "Most days or every day")),
    ReadingQuestion("barrier", "What makes it difficult to stay consistent?", listOf("I forget to make time", "My days are busy", "I get distracted by my phone", "I don’t always understand what I read")),
    ReadingQuestion("duration", "How much time would you like to set aside?", listOf("2–5 minutes a day", "5–15 minutes a day", "30 minutes a day", "1 hour a day")),
    ReadingQuestion("content", "What would you like to explore first?", listOf("Reading one verse at a time", "Verse explanations and context", "Daily devotionals", "Guided daily prayer")),
    ReadingQuestion("stillmode", "Would you like help pausing distracting apps?", listOf("Yes, I’d like to try Stillmode", "I’d like to explore it first", "Not right now"))
)
