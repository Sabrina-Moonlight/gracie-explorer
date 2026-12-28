package com.raival.compose.file.explorer.screen.main.tab.files.task

import com.raival.compose.file.explorer.App.Companion.globalClass
import com.raival.compose.file.explorer.App.Companion.logger
import com.raival.compose.file.explorer.R
import com.raival.compose.file.explorer.common.emptyString
import com.raival.compose.file.explorer.common.toFormattedDate
import com.raival.compose.file.explorer.screen.main.tab.files.holder.ContentHolder
import com.raival.compose.file.explorer.screen.main.tab.files.holder.LocalFileHolder
import com.raival.compose.file.explorer.screen.main.tab.files.holder.ZipFileHolder
import com.raival.compose.file.explorer.screen.main.tab.files.misc.FileMimeType.apkFileType
import com.reandroid.archive.ZipAlign

class DeleteTask(
    val sourceContent: List<ContentHolder>
) : Task() {
    private var parameters: DeleteTaskParameters? = null
    private var pendingContent = arrayListOf<DeleteContentItem>()

    override val metadata = System.currentTimeMillis().toFormattedDate().let { time ->
        TaskMetadata(
            id = id,
            creationTime = time,
            title = globalClass.resources.getString(R.string.delete),
            subtitle = globalClass.resources.getString(R.string.task_subtitle, sourceContent.size),
            displayDetails = sourceContent.joinToString(", ") { it.displayName },
            fullDetails = buildString {
                sourceContent.forEachIndexed { index, source ->
                    append(source.displayName)
                    append("\n")
                }
                append("\n")
                append(time)
            },
            isCancellable = true,
            canMoveToBackground = true
        )
    }

    override val progressMonitor = TaskProgressMonitor(
        status = TaskStatus.PENDING,
        taskTitle = metadata.title,
    )

    override fun getCurrentStatus() = progressMonitor.status

    override suspend fun validate() = sourceContent.find { !it.isValid() } == null

    private fun markAsFailed(info: String) {
        progressMonitor.apply {
            status = TaskStatus.FAILED
            summary = info
            progress = 0f
        }
    }

    private fun markAsAborted() {
        progressMonitor.apply {
            status = TaskStatus.PAUSED
            summary = globalClass.getString(R.string.task_aborted)
        }
    }

    override suspend fun run() {
        if (parameters == null) {
            markAsFailed(globalClass.getString(R.string.unable_to_continue_task))
            return
        }
        run(parameters!!)
    }

    override suspend fun run(params: TaskParameters) {
        parameters = params as DeleteTaskParameters
        progressMonitor.status = TaskStatus.RUNNING
        protect = false

        // Check abortion early
        if (aborted) {
            markAsAborted()
            return
        }

        if (sourceContent.isEmpty()) {
            markAsFailed(globalClass.resources.getString(R.string.task_summary_no_src))
            return
        }

        progressMonitor.apply {
            processName = globalClass.resources.getString(R.string.preparing)
            progress = 0.05f
        }

        if (pendingContent.isEmpty()) {
            sourceContent.forEach { content ->
                pendingContent.add(
                    DeleteContentItem(source = content, status = TaskContentStatus.PENDING)
                )
            }
        }

        progressMonitor.apply {
            totalContent = pendingContent.size
            processName = globalClass.getString(R.string.deleting)
            progress = 0.1f
        }

        // Check source type only once using the first item
        val sampleContent = sourceContent.first()
        when (sampleContent) {
            is LocalFileHolder -> handleLocalFileDeletion()
            is ZipFileHolder -> handleZipFileDeletion()
            else -> {
                markAsFailed(globalClass.getString(R.string.unsupported_source_type))
                return
            }
        }

        // Handle APK alignment if needed
        if (progressMonitor.status == TaskStatus.RUNNING && sampleContent is ZipFileHolder) {
            if (sampleContent.zipTree.source.extension == apkFileType) {
                // Check abortion before alignment
                if (aborted) {
                    markAsAborted()
                    return
                }

                progressMonitor.apply {
                    processName = globalClass.resources.getString(R.string.aligning_apk)
                    progress = 0.95f
                    contentName = emptyString
                }

                try {
                    ZipAlign.alignApk(sampleContent.zipTree.source.file)
                } catch (e: Exception) {
                    // Don't fail the entire task for alignment issues
                    logger.logError(e)
                }
            }
        }

        if (progressMonitor.status == TaskStatus.RUNNING) {
            progressMonitor.apply {
                status = TaskStatus.SUCCESS
                progress = 1.0f
                processName = globalClass.getString(R.string.completed)
                summary = globalClass.getString(
                    R.string.task_completed
                )
            }
        }
    }

    private suspend fun handleLocalFileDeletion() {
        // Every file and folder counts, so deleting one big folder moves the bar too
        progressMonitor.apply {
            processName = globalClass.resources.getString(R.string.counting_files)
            progress = -1f
        }
        val total = pendingContent
            .filter { it.status == TaskContentStatus.PENDING }
            .sumOf { (it.source as LocalFileHolder).file.walkTopDown().count() }
        var deleted = 0
        progressMonitor.processName = globalClass.getString(R.string.deleting)

        pendingContent.forEachIndexed { index, itemToDelete ->
            if (aborted) {
                markAsAborted()
                return
            }

            if (itemToDelete.status == TaskContentStatus.PENDING) {
                progressMonitor.apply {
                    contentName = itemToDelete.source.displayName
                    remainingContent = pendingContent.size - (index + 1)
                }

                try {
                    val localFile = itemToDelete.source as LocalFileHolder
                    val removed = localFile.file.deleteWithProgress { file ->
                        deleted++
                        progressMonitor.contentName = file.name
                        progressMonitor.progress =
                            (deleted.toFloat() / total.coerceAtLeast(1)).coerceAtMost(1f)
                    }
                    if (removed) {
                        itemToDelete.status = TaskContentStatus.SUCCESS
                    } else {
                        throw Exception(globalClass.getString(R.string.failed_to_delete_file))
                    }
                } catch (e: Exception) {
                    logger.logError(e)
                    markAsFailed(
                        globalClass.resources.getString(
                            R.string.task_summary_failed,
                            e.message ?: emptyString
                        )
                    )
                    return
                }
            }
        }
    }

    private fun handleZipFileDeletion() {
        val sourceZipFile = (sourceContent.first() as ZipFileHolder).zipTree.source.file
        val items = pendingContent.filter { it.status == TaskContentStatus.PENDING }

        try {
            // Check abortion before processing
            if (aborted) {
                markAsAborted()
                return
            }

            progressMonitor.apply {
                processName = globalClass.getString(R.string.updating)
                progress = -1f
            }

            // What stays is copied as it is, without compressing it again
            removeZipEntries(
                zip = sourceZipFile,
                targets = items.map { it.source.uniquePath to it.source.isFolder },
                isCancelled = { aborted }
            ) { fraction, name ->
                progressMonitor.contentName = name
                progressMonitor.progress = 0.9f * fraction
            }

            items.forEach { it.status = TaskContentStatus.SUCCESS }
        } catch (e: Exception) {
            // Stopping throws too, and leaves the original zip untouched
            if (aborted) {
                markAsAborted()
                return
            }
            logger.logError(e)
            markAsFailed(
                globalClass.resources.getString(
                    R.string.task_summary_failed,
                    e.message ?: emptyString
                )
            )
        }
    }

    override suspend fun continueTask() {
        if (parameters == null) {
            markAsFailed(globalClass.getString(R.string.unable_to_continue_task))
            return
        }
        run(parameters!!)
    }

    override fun setParameters(params: TaskParameters) {
        parameters = params as DeleteTaskParameters
    }

    internal data class DeleteContentItem(
        val source: ContentHolder,
        var status: TaskContentStatus
    )
}