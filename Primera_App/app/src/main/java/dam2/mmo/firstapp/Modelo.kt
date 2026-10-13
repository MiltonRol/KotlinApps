package dam2.mmo.firstapp

import android.view.View
import android.widget.Button
import android.widget.ImageView

class Model{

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

    fun resultado(seleccion:Int, posicion:Int): Boolean =
        (seleccion == posicion)

}