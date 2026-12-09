package foxlost.miracast.sink

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible

class RootAccessCheck : ViewModel() {
    internal var result by mutableStateOf<RootAccessResult?>(null)
        private set
    var checking by mutableStateOf(false)
        private set
    var showNotice by mutableStateOf(false)
        private set

    fun checkIfNeeded() {
        if (result == null) check()
    }

    fun check() {
        if (checking) return
        checking = true
        showNotice = false
        viewModelScope.launch {
            try {
                result = runInterruptible(Dispatchers.IO) { checkRootAccess() }
                showNotice = true
            } finally {
                checking = false
            }
        }
    }

    fun dismissNotice() {
        showNotice = false
    }
}
