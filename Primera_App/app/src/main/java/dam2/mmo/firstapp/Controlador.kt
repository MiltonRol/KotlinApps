package dam2.mmo.firstapp

import android.view.View
import android.widget.ImageView

i

class Controlador {

    lateinit var cocos3 : List<ImageView>
    lateinit var cocos6 : List<ImageView>
    lateinit var cocosView: List<ImageView>
    lateinit var listener: View.OnClickListener
    var modo : Boolean = false //False = 3 Cubiletes ---- True = 6 Cubiletes
    var playing : Boolean = false
    var seleccion: Int = -1

    val modelo: Model = Model()

    modelo.gameMode()

    fun oreja(){
        listener = View.OnClickListener { view ->

            if (view.id == start.id){
                if (playing == false){
                    playing = true
                }else{
                    playing = false
                }

            }else if (view.id == cocosView[0].id){
                seleccion = 1
            }else if(view.id == cocosView[1].id){
                seleccion = 2
            }else if(view.id == cocosView[2].id){
                seleccion = 3
            }else if(view.id == cocosView[3].id){
                seleccion = 4
            }else if(view.id == cocosView[4].id){
                seleccion = 5
            }else if(view.id == cocosView[5].id){
                seleccion = 6
            }
        }

    }


}