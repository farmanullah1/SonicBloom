package com.example.ui.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Formats an offline plain-text Library Health & Hygiene summary suitable for
 * sharing via Android's standard share sheet.
 */
object LibraryHealthReportFormatter {

    fun formatText(
        report: LibraryHealthReport,
        tagSuggestions: List<FilenameTagSuggestion> = emptyList(),
        casingGroups: List<TagCasingGroup> = emptyList(),
        titleSuggestions: List<TitleCleanupSuggestion> = emptyList(),
        generatedAtMs: Long = System.currentTimeMillis()
    ): String {
        val dateText = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(generatedAtMs))
        return buildString {
            appendLine("SonicBloom Library Health Report")
            appendLine("Generated: $dateText")
            appendLine("--------------------------------")
            appendLine("Total metadata/file checks: ${report.totalIssueCount}")
            appendLine("• Broken / empty URIs: ${report.brokenUriTracks.size}")
            appendLine("• Zero-byte audio files: ${report.zeroByteTracks.size}")
            appendLine("• Missing Artist tag: ${report.missingArtistTracks.size}")
            appendLine("• Missing Album tag: ${report.missingAlbumTracks.size}")
            appendLine("• Missing Genre tag: ${report.missingGenreTracks.size}")
            appendLine("• Missing Year tag: ${report.missingYearTracks.size}")
            appendLine("• Missing Cover Art: ${report.missingArtTracks.size}")
            appendLine()
            appendLine("Cleanup Opportunities")
            appendLine("• Filename-to-tag matches: ${tagSuggestions.size}")
            appendLine("• Inconsistent casing groups: ${casingGroups.size}")
            appendLine("• Cluttered track titles: ${titleSuggestions.size}")

            if (report.brokenUriTracks.isNotEmpty()) {
                appendLine()
                appendLine("Sample Broken URIs:")
                report.brokenUriTracks.take(5).forEach { track ->
                    appendLine("  - ${track.title} (${track.artist})")
                }
            }
            if (casingGroups.isNotEmpty()) {
                appendLine()
                appendLine("Sample Casing Merges:")
                casingGroups.take(5).forEach { group ->
                    appendLine("  - ${group.field.label}: ${group.canonicalValue} <- ${group.variants.joinToString(", ")}")
                }
            }
        }.trimEnd()
    }
}
