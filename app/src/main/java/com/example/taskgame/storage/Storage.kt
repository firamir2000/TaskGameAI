package com.example.taskgame.storage

import android.content.Context
import com.example.taskgame.model.Quest
import com.example.taskgame.model.SubTask

private const val PREFS = "task_game_ai"
private const val XP_KEY = "xp"
private const val COINS_KEY = "coins"
private const val QUESTS_KEY = "quests"
private const val QUEST_SEPARATOR = "###QUEST###"
private const val SUB_SEPARATOR = "###SUB###"
private const val FIELD = "|||"

fun saveXp(context: Context, value: Int) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit()
        .putInt(XP_KEY, value)
        .apply()
}

fun loadXp(context: Context): Int {
    return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getInt(XP_KEY, 0)
}

fun saveCoins(context: Context, value: Int) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit()
        .putInt(COINS_KEY, value)
        .apply()
}

fun loadCoins(context: Context): Int {
    return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getInt(COINS_KEY, 0)
}

fun saveQuests(context: Context, quests: List<Quest>) {
    val encoded = quests.joinToString(QUEST_SEPARATOR) { quest ->
        val subs = quest.subtasks.joinToString(SUB_SEPARATOR) { sub ->
            listOf(sub.id, sub.text, sub.done).joinToString(FIELD)
        }
        listOf(quest.id, quest.title, quest.expanded, quest.done, subs).joinToString(FIELD)
    }

    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(QUESTS_KEY, encoded)
        .apply()
}

fun loadQuests(context: Context): List<Quest> {
    val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getString(QUESTS_KEY, "") ?: ""

    if (raw.isBlank()) return emptyList()

    return raw.split(QUEST_SEPARATOR).mapNotNull { questRaw ->
        val top = questRaw.split(FIELD)
        if (top.size < 5) return@mapNotNull null

        val id = top[0].toIntOrNull() ?: return@mapNotNull null
        val title = top[1]
        val expanded = top[2].toBoolean()
        val done = top[3].toBoolean()
        val subsRaw = top.subList(4, top.size).joinToString(FIELD)

        val subtasks = if (subsRaw.isBlank()) {
            emptyList()
        } else {
            subsRaw.split(SUB_SEPARATOR).mapNotNull { subRaw ->
                val s = subRaw.split(FIELD)
                if (s.size < 3) return@mapNotNull null
                SubTask(
                    id = s[0].toIntOrNull() ?: return@mapNotNull null,
                    text = s[1],
                    done = s[2].toBoolean()
                )
            }
        }

        Quest(id = id, title = title, expanded = expanded, done = done, subtasks = subtasks)
    }
}
