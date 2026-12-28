package app.silo.notes.domain.model

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

enum class NoteTemplateId(val storageKey: String) {
    BLANK("blank"),
    MEETING("meeting"),
    JOURNAL("journal"),
    PROJECT("project"),
    STUDY("study"),
    CHECKLIST("checklist");

    companion object {
        fun fromKey(key: String?): NoteTemplateId =
            entries.firstOrNull { it.storageKey == key } ?: BLANK
    }
}

data class BuiltTemplateContent(
    val title: String,
    val blocks: List<NoteBlock>
)

/**
 * Generates structured, bilingual note templates ready for immediate editing.
 */
object NoteTemplateFactory {

    fun build(
        templateId: NoteTemplateId,
        isArabic: Boolean = Locale.getDefault().language.equals("ar", ignoreCase = true)
    ): BuiltTemplateContent {
        val today = LocalDate.now().format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()))
        fun blk(type: BlockType, text: String = "", checked: Boolean = false) = NoteBlock(
            id = UUID.randomUUID().toString(),
            noteId = "",
            type = type,
            position = 0,
            text = text,
            isChecked = checked
        )

        return when (templateId) {
            NoteTemplateId.BLANK -> BuiltTemplateContent(
                title = "",
                blocks = listOf(blk(BlockType.BODY, ""))
            )

            NoteTemplateId.MEETING -> if (isArabic) {
                BuiltTemplateContent(
                    title = "محضر اجتماع — $today",
                    blocks = listOf(
                        blk(BlockType.CALLOUT, "الهدف الرئيسي من الاجتماع والقرارات المتوقعة"),
                        blk(BlockType.HEADING_2, "المحاور الأساسية"),
                        blk(BlockType.BULLET_LIST, ""),
                        blk(BlockType.HEADING_2, "المهام والخطوات التالية"),
                        blk(BlockType.CHECKLIST, ""),
                        blk(BlockType.HEADING_2, "ملاحظات إضافية"),
                        blk(BlockType.BODY, "")
                    )
                )
            } else {
                BuiltTemplateContent(
                    title = "Meeting Notes — $today",
                    blocks = listOf(
                        blk(BlockType.CALLOUT, "Meeting goal & key context"),
                        blk(BlockType.HEADING_2, "Agenda"),
                        blk(BlockType.BULLET_LIST, ""),
                        blk(BlockType.HEADING_2, "Action Items"),
                        blk(BlockType.CHECKLIST, ""),
                        blk(BlockType.HEADING_2, "Notes & Decisions"),
                        blk(BlockType.BODY, "")
                    )
                )
            }

            NoteTemplateId.JOURNAL -> if (isArabic) {
                BuiltTemplateContent(
                    title = "يوميات — $today",
                    blocks = listOf(
                        blk(BlockType.QUOTE, "ما الذي يستحق تركيزي الكامل اليوم؟"),
                        blk(BlockType.HEADING_2, "أهم ثلاث أولويات"),
                        blk(BlockType.CHECKLIST, ""),
                        blk(BlockType.CHECKLIST, ""),
                        blk(BlockType.CHECKLIST, ""),
                        blk(BlockType.HEADING_2, "تأملات وأفكار"),
                        blk(BlockType.BODY, "")
                    )
                )
            } else {
                BuiltTemplateContent(
                    title = "Daily Journal — $today",
                    blocks = listOf(
                        blk(BlockType.QUOTE, "What deserves my clearest attention today?"),
                        blk(BlockType.HEADING_2, "Top Priorities"),
                        blk(BlockType.CHECKLIST, ""),
                        blk(BlockType.CHECKLIST, ""),
                        blk(BlockType.CHECKLIST, ""),
                        blk(BlockType.HEADING_2, "Reflections"),
                        blk(BlockType.BODY, "")
                    )
                )
            }

            NoteTemplateId.PROJECT -> if (isArabic) {
                BuiltTemplateContent(
                    title = "خطة مشروع جديد",
                    blocks = listOf(
                        blk(BlockType.CALLOUT, "ملخص الفكرة والقيمة المستهدفة"),
                        blk(BlockType.HEADING_2, "الأهداف"),
                        blk(BlockType.NUMBERED_LIST, ""),
                        blk(BlockType.HEADING_2, "المراحل والتنفيذ"),
                        blk(BlockType.CHECKLIST, ""),
                        blk(BlockType.DIVIDER),
                        blk(BlockType.HEADING_2, "المخاطر والأسئلة المفتوحة"),
                        blk(BlockType.BULLET_LIST, "")
                    )
                )
            } else {
                BuiltTemplateContent(
                    title = "Project Brief",
                    blocks = listOf(
                        blk(BlockType.CALLOUT, "Problem statement & desired outcome"),
                        blk(BlockType.HEADING_2, "Core Objectives"),
                        blk(BlockType.NUMBERED_LIST, ""),
                        blk(BlockType.HEADING_2, "Milestones"),
                        blk(BlockType.CHECKLIST, ""),
                        blk(BlockType.DIVIDER),
                        blk(BlockType.HEADING_2, "Open Questions"),
                        blk(BlockType.BULLET_LIST, "")
                    )
                )
            }

            NoteTemplateId.STUDY -> if (isArabic) {
                BuiltTemplateContent(
                    title = "ملاحظات دراسة وقراءة",
                    blocks = listOf(
                        blk(BlockType.CAPTION, "المصدر / الكاتب"),
                        blk(BlockType.HEADING_2, "الأفكار الرئيسية"),
                        blk(BlockType.BULLET_LIST, ""),
                        blk(BlockType.HEADING_2, "اقتباسات مهمّة"),
                        blk(BlockType.QUOTE, ""),
                        blk(BlockType.HEADING_2, "الخلاصة والتطبيق"),
                        blk(BlockType.BODY, "")
                    )
                )
            } else {
                BuiltTemplateContent(
                    title = "Reading & Study Notes",
                    blocks = listOf(
                        blk(BlockType.CAPTION, "Source / Author"),
                        blk(BlockType.HEADING_2, "Key Takeaways"),
                        blk(BlockType.BULLET_LIST, ""),
                        blk(BlockType.HEADING_2, "Notable Quotes"),
                        blk(BlockType.QUOTE, ""),
                        blk(BlockType.HEADING_2, "Summary & Next Steps"),
                        blk(BlockType.BODY, "")
                    )
                )
            }

            NoteTemplateId.CHECKLIST -> if (isArabic) {
                BuiltTemplateContent(
                    title = "قائمة مهام",
                    blocks = listOf(
                        blk(BlockType.CHECKLIST, ""),
                        blk(BlockType.CHECKLIST, ""),
                        blk(BlockType.CHECKLIST, "")
                    )
                )
            } else {
                BuiltTemplateContent(
                    title = "Checklist",
                    blocks = listOf(
                        blk(BlockType.CHECKLIST, ""),
                        blk(BlockType.CHECKLIST, ""),
                        blk(BlockType.CHECKLIST, "")
                    )
                )
            }
        }
    }
}
