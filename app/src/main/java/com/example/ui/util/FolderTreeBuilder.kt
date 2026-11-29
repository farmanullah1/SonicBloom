package com.example.ui.util

import com.example.data.model.AudioTrack
import com.example.data.model.FolderTreeNode

object FolderTreeBuilder {

    fun buildRoot(tracks: List<AudioTrack>): FolderTreeNode {
        return buildNode(
            name = "Library",
            fullPath = "",
            tracks = tracks
        )
    }

    fun findNode(root: FolderTreeNode, path: String): FolderTreeNode {
        val normalized = normalizePath(path)
        if (normalized.isEmpty()) return root
        val segments = normalized.split('/')
        var current = root
        for (segment in segments) {
            current = current.childFolders.firstOrNull {
                it.name.equals(segment, ignoreCase = true)
            } ?: return current
        }
        return current
    }

    fun collectTracksRecursive(node: FolderTreeNode): List<AudioTrack> {
        val result = mutableListOf<AudioTrack>()
        result.addAll(node.tracks)
        node.childFolders.forEach { child ->
            result.addAll(collectTracksRecursive(child))
        }
        return result
    }

    fun normalizePath(raw: String): String {
        return raw.trim()
            .replace('\\', '/')
            .trim('/')
            .split('/')
            .filter { it.isNotBlank() }
            .joinToString("/")
    }

    private fun buildNode(
        name: String,
        fullPath: String,
        tracks: List<AudioTrack>
    ): FolderTreeNode {
        val prefix = if (fullPath.isEmpty()) "" else "$fullPath/"
        val directTracks = mutableListOf<AudioTrack>()
        val groupedByNextSegment = linkedMapOf<String, MutableList<AudioTrack>>()

        for (track in tracks) {
            val rel = normalizePath(track.relativeFolderPath.ifBlank { track.folderName })
            if (rel == fullPath) {
                directTracks.add(track)
            } else if (fullPath.isEmpty() || rel.startsWith(prefix, ignoreCase = true)) {
                val remainder = if (fullPath.isEmpty()) rel else rel.substring(prefix.length)
                val nextSeg = remainder.substringBefore('/').trim()
                if (nextSeg.isEmpty()) {
                    directTracks.add(track)
                } else {
                    groupedByNextSegment.getOrPut(nextSeg) { mutableListOf() }.add(track)
                }
            }
        }

        val children = groupedByNextSegment.entries
            .sortedBy { it.key.lowercase() }
            .map { (segment, childTracks) ->
                val childPath = if (fullPath.isEmpty()) segment else "$fullPath/$segment"
                buildNode(
                    name = segment,
                    fullPath = childPath,
                    tracks = childTracks
                )
            }

        val sortedDirect = directTracks.sortedBy { it.title.lowercase() }
        val total = sortedDirect.size + children.sumOf { it.totalTrackCount }
        return FolderTreeNode(
            name = name,
            fullPath = fullPath,
            directTrackCount = sortedDirect.size,
            totalTrackCount = total,
            childFolders = children,
            tracks = sortedDirect
        )
    }
}
