# Volumen+ (Android)

Dos controles:
1. **Volumen del sistema** (multimedia), con todos sus pasos.
2. **Ajuste fino** de −40 dB a +15 dB en pasos de 0,5 dB: baja MUCHO más que el mínimo del móvil
   (ideal de noche o con el altavoz demasiado fuerte) y también puede reforzar por encima del máximo.
   Funciona en segundo plano (notificación "Volumen+ activo") para YouTube, WhatsApp, música, etc.

## Cómo obtener el APK sin instalar nada (GitHub)
1. Crea un repositorio nuevo en github.com y sube el contenido de esta carpeta
   (incluida la carpeta oculta `.github`).
2. Ve a la pestaña **Actions** → "Compilar APK" se ejecuta solo (unos 4 min).
3. Al terminar, descarga el artefacto **VolumenPlus-apk** (zip con `app-debug.apk`).
4. Pásalo al móvil, ábrelo y permite "Instalar apps desconocidas".

## Alternativa
Abrir la carpeta con Android Studio → Build → Build APK(s).

Nota: algunos fabricantes limitan los efectos de audio globales; si en tu móvil no hace efecto, dímelo.
