package bin.mt.file.content

import android.app.Activity
import android.os.Bundle

/**
 * Activity rỗng đi kèm MTDataFilesProvider chính thức của MT Manager (https://github.com/L-JINBIN/MTDataFilesProvider):
 * MT mở nó để đánh thức app trước khi truy cập provider, rồi nó tự đóng ngay. Tên lớp phải giữ nguyên để MT tìm được.
 */
class MTDataFilesWakeUpActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        finish()
    }
}
