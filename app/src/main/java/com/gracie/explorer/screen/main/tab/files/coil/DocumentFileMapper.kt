package com.gracie.explorer.screen.main.tab.files.coil

import coil3.map.Mapper
import coil3.request.Options
import com.gracie.explorer.screen.main.tab.files.holder.ContentHolder
import com.gracie.explorer.screen.main.tab.files.holder.LocalFileHolder
import com.gracie.explorer.screen.main.tab.files.holder.ZipFileHolder

class DocumentFileMapper : Mapper<ContentHolder, Any> {
    override fun map(data: ContentHolder, options: Options): Any? {
        return when {
            data is LocalFileHolder && canUseCoil(data) -> data.file
            data is ZipFileHolder && !data.isFolder -> data
            else -> null
        }
    }
}