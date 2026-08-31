# Tungsteno Power: reglas específicas de la aplicación.
# R8 conserva automáticamente los componentes declarados en el manifiesto.
# Se mantienen los nombres de modelos persistidos para permitir futuras migraciones.
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-dontwarn org.jetbrains.annotations.**
