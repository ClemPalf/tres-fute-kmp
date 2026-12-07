package com.tresfute.kmp.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tresfute.kmp.core.solver.DensePolicyNetwork
import com.tresfute.kmp.core.solver.MatchLookaheadPlanner
import com.tresfute.kmp.core.storage.DefaultPaperSessionRepository
import com.tresfute.kmp.core.storage.createPlatformSessionStorage
import com.tresfute.kmp.feature.companion.presentation.AdvisorViewModel
import com.tresfute.kmp.feature.companion.presentation.PaperCompanionViewModel
import com.tresfute.kmp.feature.companion.ui.PaperCompanionScreen
import tres_fute_kmp.composeapp.generated.resources.Res

@Composable
public fun App() {
    val repository = remember { DefaultPaperSessionRepository(createPlatformSessionStorage()) }
    val companionViewModel = viewModel {
        PaperCompanionViewModel(repository = repository)
    }
    val advisorViewModel = viewModel {
        AdvisorViewModel(
            advisorLoader = {
                val bytes = Res.readBytes("files/tres_fute_policy_3p.bin")
                MatchLookaheadPlanner(DensePolicyNetwork.fromBinary(bytes))
            },
        )
    }

    PaperCompanionScreen(
        companionViewModel = companionViewModel,
        advisorViewModel = advisorViewModel,
    )
}
