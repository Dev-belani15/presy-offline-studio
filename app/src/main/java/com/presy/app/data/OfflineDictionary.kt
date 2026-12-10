package com.presy.app.data

data class WordLookupResult(
    val word: String,
    val partOfSpeech: String,
    val definition: String,
    val inBookMatches: Int = 0
)

object OfflineDictionary {
    private val entries: Map<String, Pair<String, String>> = mapOf(
        "adventure" to ("noun" to "An unusual, exciting, or daring experience or journey."),
        "ally" to ("noun" to "A person or group that cooperates with or supports another."),
        "ambition" to ("noun" to "A strong desire and determination to achieve success."),
        "ancient" to ("adj." to "Belonging to the very distant past; no longer in existence."),
        "betray" to ("verb" to "To expose someone to danger by breaking trust or loyalty."),
        "brave" to ("adj." to "Ready to face and endure danger or pain; showing courage."),
        "burden" to ("noun" to "A heavy load, responsibility, or emotional weight carried by someone."),
        "chaos" to ("noun" to "Complete disorder and confusion."),
        "chronicle" to ("noun" to "A factual or narrative written account of important events in order."),
        "courage" to ("noun" to "The ability to do something that frightens you; strength in adversity."),
        "destiny" to ("noun" to "The events that will necessarily happen to a person in the future."),
        "echo" to ("noun" to "A repetition or imitation of a sound, idea, or feeling."),
        "enigma" to ("noun" to "A person or thing that is mysterious, puzzling, or difficult to understand."),
        "epilogue" to ("noun" to "A section at the end of a book that serves as a conclusion."),
        "eternal" to ("adj." to "Lasting or existing forever; without end."),
        "fate" to ("noun" to "The development of events beyond a person's control."),
        "forge" to ("verb" to "To create something strong, enduring, or successful through effort."),
        "gateway" to ("noun" to "An opening or means of achieving access to another place or state."),
        "glimpse" to ("noun" to "A momentary or partial view of something."),
        "guardian" to ("noun" to "A defender, protector, or keeper."),
        "horizon" to ("noun" to "The line where the earth seems to meet the sky; limit of experience."),
        "illusion" to ("noun" to "A deceptive appearance or false impression of reality."),
        "journey" to ("noun" to "An act of traveling from one place to another; personal growth over time."),
        "legacy" to ("noun" to "Something handed down from the past or left behind by a predecessor."),
        "legend" to ("noun" to "A traditional story widely known and remembered across generations."),
        "labyrinth" to ("noun" to "A complicated irregular network of passages; a maze."),
        "melancholy" to ("noun" to "A feeling of pensive, deep sadness."),
        "momentum" to ("noun" to "The force or speed gained by motion or a series of events."),
        "mystery" to ("noun" to "Something difficult or impossible to understand or explain."),
        "narrative" to ("noun" to "A spoken or written account of connected events; a story."),
        "nemesis" to ("noun" to "A long-standing rival or inescapable agent of downfall."),
        "oath" to ("noun" to "A solemn promise, often invoking a sacred witness."),
        "odyssey" to ("noun" to "A long, eventful, and adventurous journey."),
        "omen" to ("noun" to "An event regarded as a sign of good or evil to come."),
        "paradox" to ("noun" to "A seemingly self-contradictory statement that reveals a deeper truth."),
        "peril" to ("noun" to "Serious and immediate danger."),
        "phantom" to ("noun" to "A ghost or figment of the imagination."),
        "pinnacle" to ("noun" to "The most successful point; the culmination or peak."),
        "prophecy" to ("noun" to "A prediction of what will happen in the future."),
        "quest" to ("noun" to "A long or arduous search for something."),
        "realm" to ("noun" to "A kingdom or a field/domain of activity or interest."),
        "redemption" to ("noun" to "The action of saving or being saved from error, sin, or downfall."),
        "resilience" to ("noun" to "The capacity to withstand or recover quickly from difficulties."),
        "revelation" to ("noun" to "A surprising and previously unknown fact made known."),
        "sanctuary" to ("noun" to "A place of refuge or safety."),
        "sentinel" to ("noun" to "A guard or watchman who keeps watch."),
        "shadow" to ("noun" to "A dark shape or hidden influence cast behind someone or something."),
        "solitude" to ("noun" to "The state or situation of being alone."),
        "sovereign" to ("noun" to "A supreme ruler, especially a monarch."),
        "specter" to ("noun" to "A ghost or a looming threat."),
        "tempest" to ("noun" to "A violent windy storm or emotional upheaval."),
        "threshold" to ("noun" to "A point of entry or beginning of a new state."),
        "twilight" to ("noun" to "The soft glowing light from the sky when the sun is below the horizon."),
        "valor" to ("noun" to "Great courage in the face of danger, especially in battle."),
        "vengeance" to ("noun" to "Punishment inflicted in retaliation for an injury or wrong."),
        "verdict" to ("noun" to "A decision or judgment made after careful consideration."),
        "vigil" to ("noun" to "A period of keeping awake during the time usually spent asleep."),
        "wanderer" to ("noun" to "A person who travels aimlessly from place to place."),
        "whisper" to ("verb" to "To speak very softly using one's breath rather than vocal cords."),
        "zenith" to ("noun" to "The time at which something is most powerful or successful.")
    )

    fun lookup(rawWord: String, chapters: List<ChapterContent> = emptyList()): WordLookupResult {
        val cleaned = rawWord.trim().lowercase().replace(Regex("[^a-z'-]"), "")
        if (cleaned.isBlank()) {
            return WordLookupResult(rawWord, "word", "Tap any word or sentence to highlight or search in this book.")
        }
        val direct = entries[cleaned]
            ?: entries[cleaned.removeSuffix("s")]
            ?: entries[cleaned.removeSuffix("es")]
            ?: entries[cleaned.removeSuffix("ed")]
            ?: entries[cleaned.removeSuffix("ing")]

        val occurrences = if (chapters.isEmpty()) 0 else {
            val regex = Regex("\\b${Regex.escape(cleaned)}\\b", RegexOption.IGNORE_CASE)
            chapters.sumOf { ch -> regex.findAll(ch.fullText).count() }
        }

        return if (direct != null) {
            WordLookupResult(
                word = cleaned.replaceFirstChar { it.uppercase() },
                partOfSpeech = direct.first,
                definition = direct.second,
                inBookMatches = occurrences
            )
        } else {
            WordLookupResult(
                word = cleaned.replaceFirstChar { it.uppercase() },
                partOfSpeech = "in-book lookup",
                definition = "Appears $occurrences time(s) in this book. You can highlight this line or add a personal note offline.",
                inBookMatches = occurrences
            )
        }
    }
}
