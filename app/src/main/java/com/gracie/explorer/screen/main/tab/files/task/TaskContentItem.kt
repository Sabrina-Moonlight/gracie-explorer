package com.gracie.explorer.screen.main.tab.files.task

import com.gracie.explorer.screen.main.tab.files.holder.ContentHolder

data class TaskContentItem(
    val content: ContentHolder,
    val relativePath: String,
    var status: TaskContentStatus
)