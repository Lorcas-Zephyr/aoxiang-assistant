package cn.nwpu.campus.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * Platform bridge implemented by Android (CampusShell + MainActivity) and HarmonyOS (ArkTS/NAPI).
 */
interface CampusPlatformBridge {
    fun loadSnapshot(longSessionBusy: Boolean): CampusSnapshotModel
    fun sendAction(action: String, value: String = "")
    fun updatePreferences(pairs: Map<String, Any?>)
    fun saveChecklists(lists: List<ChecklistModel>)
    fun saveEvents(events: List<EventModel>)
    fun copyToClipboard(label: String, text: String)
    fun exportBackupJson(): String
    fun importBackupText(rawText: String): Result<String>
    fun checkEventConflict(candidate: EventModel): String?
    @Composable
    fun SupportQrContent()
}

@Composable
fun <T> rememberRetainedValue(value: T?): T? {
    var retained by remember { mutableStateOf(value) }
    if (value != null) retained = value
    return retained
}

@Stable
class CampusAppController(
    val bridge: CampusPlatformBridge,
) {
    var snapshot by mutableStateOf(bridge.loadSnapshot(false))
        private set
    var syncStatus by mutableStateOf("")
        private set
    var requestedTab by mutableIntStateOf(-1)
        private set
    var requestedTabNonce by mutableIntStateOf(0)
        private set
    var openBusNonce by mutableIntStateOf(0)
        private set
    var toastEvent by mutableStateOf<CampusToastModel?>(null)
        private set
    var decisionModal by mutableStateOf<NativeDecisionModalModel?>(null)
        private set
    var credentialsModal by mutableStateOf<NativeCredentialsModalModel?>(null)
        private set
    var smsModal by mutableStateOf<NativeSmsModalModel?>(null)
        private set

    private var toastSeq = 0
    private var longSessionBusy = false

    fun refresh() {
        snapshot = bridge.loadSnapshot(longSessionBusy)
    }

    fun setLongSessionBusy(busy: Boolean) {
        longSessionBusy = busy
        refresh()
    }

    fun updateSyncStatus(status: String) {
        syncStatus = status
    }

    fun selectAndroidTab(tabIndex: Int) {
        if (tabIndex == 6) {
            openBusNonce++
        } else {
            requestedTab = tabIndex
            requestedTabNonce++
        }
    }

    fun notifyToast(message: String, longDuration: Boolean = false) {
        val cleaned = message.trim()
        if (cleaned.isEmpty()) return
        val (title, subtitle) = splitToastMessage(cleaned)
        val duration = if (longDuration || subtitle != null) 3200L else 2200L
        toastSeq++
        toastEvent = CampusToastModel(
            seq = toastSeq,
            title = title,
            subtitle = subtitle,
            durationMillis = duration,
        )
    }

    fun dismissToast() {
        toastEvent = null
    }

    private fun splitToastMessage(message: String): Pair<String, String?> {
        if (message.length <= 18) return message to null
        val delimiters = charArrayOf('，', '；', '：', ',', ';')
        val splitIndex = delimiters
            .map { message.indexOf(it, startIndex = 4) }
            .filter { it in 4..20 }
            .minOrNull()
        if (splitIndex != null && splitIndex + 1 < message.length) {
            val head = message.substring(0, splitIndex).trim()
            val tail = message.substring(splitIndex + 1).trim()
            if (head.isNotEmpty() && tail.isNotEmpty()) return head to tail
        }
        return message to null
    }

    fun showDecisionModal(modal: NativeDecisionModalModel) {
        decisionModal = modal
    }

    fun dismissDecisionModal() {
        decisionModal = null
    }

    fun showCredentialsModal(modal: NativeCredentialsModalModel) {
        credentialsModal = modal
    }

    fun dismissCredentialsModal() {
        credentialsModal = null
    }

    fun showSmsModal(modal: NativeSmsModalModel) {
        smsModal = modal
    }

    fun setSmsVerifying(verifying: Boolean, error: String = "") {
        smsModal = smsModal?.copy(verifying = verifying, error = error)
    }

    fun dismissSmsModal() {
        smsModal = null
    }

    fun sendAction(action: String, value: String = "") {
        bridge.sendAction(action, value)
    }

    fun updatePreference(vararg pairs: Pair<String, Any?>) {
        bridge.updatePreferences(pairs.toMap())
        refresh()
    }

    fun copyToClipboard(label: String, text: String) {
        bridge.copyToClipboard(label, text)
        notifyToast("已复制")
    }

    fun exportBackupJson(): String = bridge.exportBackupJson()

    fun importBackupText(rawText: String): Result<String> {
        val res = bridge.importBackupText(rawText)
        refresh()
        return res
    }

    fun checkEventConflict(candidate: EventModel): String? = bridge.checkEventConflict(candidate)

    fun toggleChecklistItem(checklistId: String, itemId: String) {
        val next = snapshot.checklists.map { list ->
            if (list.id != checklistId) list
            else list.copy(items = list.items.map { item ->
                if (item.id == itemId) item.copy(done = !item.done) else item
            })
        }
        bridge.saveChecklists(next)
        refresh()
    }

    fun addChecklistTask(checklistId: String, text: String) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return
        val newId = "item-${currentEpochMillis()}-${cleaned.hashCode().and(0xFFFF)}"
        val next = snapshot.checklists.map { list ->
            if (list.id != checklistId) list
            else list.copy(items = list.items + ChecklistItemModel(newId, cleaned, false))
        }
        bridge.saveChecklists(next)
        refresh()
    }

    fun editChecklistTask(checklistId: String, itemId: String, newText: String) {
        val cleaned = newText.trim()
        if (cleaned.isEmpty()) return
        val next = snapshot.checklists.map { list ->
            if (list.id != checklistId) list
            else list.copy(items = list.items.map { item ->
                if (item.id == itemId) item.copy(text = cleaned) else item
            })
        }
        bridge.saveChecklists(next)
        refresh()
    }

    fun deleteChecklistTask(checklistId: String, itemId: String) {
        val next = snapshot.checklists.map { list ->
            if (list.id != checklistId) list
            else list.copy(items = list.items.filterNot { it.id == itemId })
        }
        bridge.saveChecklists(next)
        refresh()
    }

    fun upsertChecklist(checklist: ChecklistModel) {
        val next = snapshot.checklists.toMutableList()
        val idx = next.indexOfFirst { it.id == checklist.id }
        if (idx >= 0) next[idx] = checklist else next.add(checklist)
        bridge.saveChecklists(next)
        refresh()
    }

    fun deleteChecklist(checklistId: String) {
        val next = snapshot.checklists.filterNot { it.id == checklistId }
        bridge.saveChecklists(next)
        refresh()
    }

    fun upsertEvent(event: EventModel) {
        val next = snapshot.events.toMutableList()
        val idx = next.indexOfFirst { it.id == event.id }
        if (idx >= 0) next[idx] = event else next.add(event)
        next.sortWith(compareBy<EventModel> { it.date }.thenBy { it.startTime })
        bridge.saveEvents(next)
        refresh()
    }

    fun deleteEvent(eventId: String) {
        val next = snapshot.events.filterNot { it.id == eventId }
        bridge.saveEvents(next)
        refresh()
    }
}
