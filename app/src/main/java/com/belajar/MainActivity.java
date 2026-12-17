package com.belajar;

package com.belajar 


import android.widget.LinearLayout
import android.widget.Button 
import android.widget.TextView 
import android.os.Bundle 
import android.app.Activity 

class MainActivity : Activity ()
{
 

override fun onCreate  (savedInstanceState : Bundle? )
{

super.onCreate  (savedInstanceState)

val layar = LinearLayout (this)
layar.orientation = LinearLayout.VERTICAL 
val tombol = Button (this)

tombol.text = "pencet disini"


layar.addView(tombol)


tombol.setOnClickListener  {
val tulisan = TextView (this)

tulisan.text = "halo guys kita lagi belajar code java "
 setContentView (tulisan)
}

setContentView (layar)
}
}



