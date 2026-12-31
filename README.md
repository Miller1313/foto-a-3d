# Foto a 3D

Convierte fotos de frente, lados y espalda en un modelo 3D `.glb`. Funciona en el navegador del teléfono, sin cuentas ni servidores: las fotos no salen del dispositivo.

Abrir: https://miller1313.github.io/foto-a-3d/

## Uso

1. Pide a una IA de imágenes las 4 vistas en fila con fondo verde (la página trae el texto listo para copiar).
2. Sube la imagen. Las vistas se separan solas: frente, lado izquierdo, espalda, lado derecho.
3. Elige el tipo de modelo y la cantidad de triángulos.
4. Descarga el `.glb`.



## Archivos

- `index.html`: motor, visor e interfaz.
- `ia/profundidad.onnx`: modelo de profundidad Depth Anything V2 Small (licencia Apache 2.0), comprimido a 8 bits.
- `ia/ort*`: ONNX Runtime Web 1.31.1 (licencia MIT), que ejecuta el modelo en el teléfono.
- `sw.js`: guarda la IA en el teléfono y permite usar varios núcleos.
- `app/`: app de Android. Usa la misma `index.html` y la misma IA. Cada cambio en `main` compila el APK y lo publica en Releases.

APK: https://github.com/Miller1313/foto-a-3d/releases/latest/download/FotoA3D.apk
