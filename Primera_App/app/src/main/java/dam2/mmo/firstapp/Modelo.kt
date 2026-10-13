package dam2.mmo.firstapp

import android.view.View
import android.widget.Button
import android.widget.ImageView
import androidx.activity.ComponentActivity

class ModeloBase: ComponentActivity() {


    lateinit var cocos3 : List<ImageView>
    lateinit var cocos6 : List<ImageView>
    lateinit var cocosView: List<ImageView>
    var start : Button = findViewById<Button>(R.id.start)
    var btnModo : Button = findViewById<Button>(R.id.modo)

    lateinit var listener: View.OnClickListener
    var modo : Boolean = false //False = 3 Cubiletes ---- True = 6 Cubiletes
    var playing : Boolean = false
    var seleccion: Int = -1

    fun initVars (){

        //INIT COCOS
        cocos3 = listOf(findViewById<ImageView>(R.id.cubilete1),findViewById<ImageView>(R.id.cubilete2),findViewById<ImageView>(R.id.cubilete3))
        cocos6 = listOf(findViewById<ImageView>(R.id.cubilete4),findViewById<ImageView>(R.id.cubilete5),findViewById<ImageView>(R.id.cubilete6))


    }


    fun gameMode(modo: Boolean){
        if (modo == false){
            cocosView = cocos3
        }else {
            cocosView = (cocos3 + cocos6)
        }
    }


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

    fun setImagen(imagen: ImageView, resultado: Boolean){
        // El Resultado == True quiere decir que ha acertado

        if (resultado == true){
            imagen.setImageResource(R.drawable.levantaok)
        }else{imagen.setImageResource(R.drawable.levantafail)}
    }

}