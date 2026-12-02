package com.tool.script.provider

import android.app.Activity
import android.os.Bundle

/**
 * Activity rỗng đi kèm provider theo chuẩn MT Manager (github.com/L-JINBIN/MTDataFilesProvider): MT mở nó để đánh thức app
 * trước khi truy cập provider, rồi nó tự đóng ngay. Manifest có thêm activity-alias mang tên gốc của thư viện chính thức
 * (`bin.mt.file.content.MTDataFilesWakeUpActivity`) trỏ về lớp này, để MT vẫn tìm thấy mà mã nguồn không cần thư mục `bin`.
 */
class MTDataFilesWakeUpActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        finish()
    }
}
