package com.uniplan.app.domain.model

enum class ClassType {
    LECTURE, PRACTICE, LAB
}

enum class WeekPattern {
    ALL, ODD, EVEN
}

enum class ExceptionStatus {
    CANCELED, MAKEUP, ROOM_CHANGED, TIME_CHANGED
}

enum class TaskStatus {
    TODO, DOING, DONE
}

enum class Priority {
    LOW, MEDIUM, HIGH
}

enum class TaskType {
    ASSIGNMENT, EXAM_PREP, PROJECT, PERSONAL
}

enum class BlockCategory {
    STUDY, WORK, REST, EXERCISE, OTHER
}

enum class RepeatRule {
    NONE, DAILY, WEEKLY
}

enum class ReminderOwner {
    CLASS, TASK, EXAM, BLOCK
}

enum class AlarmState {
    SCHEDULED, FIRED, CANCELED
}

enum class CoinTier {
    BRONZE, SILVER, GOLD, FOCUS
}

enum class CoinSource {
    TASK, FOCUS
}

enum class MoodLevel {
    ENERGETIC, FOCUSED, NORMAL, TIRED
}

enum class GoalType {
    FOCUS_HOURS, TASKS_COMPLETED, ATTENDANCE
}

enum class GoalStatus {
    ACTIVE, COMPLETED, EXPIRED
}

enum class AchievementType {
    EARLY_BIRD, FOCUS_MASTER, PERFECT_WEEK, STREAK_KING,
    FIRST_TASK, TEN_TASKS, FIFTY_TASKS, HUNDRED_TASKS,
    FIRST_FOCUS, TEN_HOURS_FOCUS, FIFTY_HOURS_FOCUS,
    WEEK_STREAK_7, WEEK_STREAK_30, COIN_COLLECTOR_100
}

enum class PomodoroPhase {
    FOCUS, SHORT_BREAK, LONG_BREAK
}
