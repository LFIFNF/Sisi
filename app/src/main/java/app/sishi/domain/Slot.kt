package app.sishi.domain

/** 一天四段：早 / 午 / 晚 / 夜。存储用小写字符串。 */
enum class Slot(val storage: String) {
    Morning("morning"),
    Afternoon("afternoon"),
    Evening("evening"),
    Night("night");

    companion object {
        fun fromStorage(value: String): Slot =
            entries.firstOrNull { it.storage == value } ?: Morning
    }
}

val Slot.label: String
    get() = when (this) {
        Slot.Morning -> "早"
        Slot.Afternoon -> "午"
        Slot.Evening -> "晚"
        Slot.Night -> "夜"
    }

/** 仅用于内部判断与开发注释，今日页 UI 不展示时间范围。 */
val Slot.hint: String
    get() = when (this) {
        Slot.Morning -> "6:00 – 11:59"
        Slot.Afternoon -> "12:00 – 17:59"
        Slot.Evening -> "18:00 – 23:59"
        Slot.Night -> "次日 0:00 – 5:59"
    }
