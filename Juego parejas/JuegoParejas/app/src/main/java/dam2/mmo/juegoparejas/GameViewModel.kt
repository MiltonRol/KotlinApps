package dam2.mmo.juegoparejas

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel


class GameViewModel:ViewModel() {
    var model by remember { mutableStateOf(ModelGame()) }

    //metodos de eventos onClick




}