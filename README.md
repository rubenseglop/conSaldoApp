# conSaldo

Aplicación Android para consultar el saldo de tarjetas MIFARE Classic 1K compatibles del Consorcio de Transportes de Andalucía. La lectura se realiza acercando la tarjeta a la parte trasera de un móvil con NFC compatible.

## Funciones
- Lectura NFC de tarjetas MIFARE Classic 1K compatibles.
- Guardar varias tarjetas en el teléfono y asignarles un nombre.
- Consultar el saldo y la fecha de la última lectura.
- Historial local de consultas por tarjeta.
- Eliminar consultas individuales o tarjetas con confirmación.
- Resumen de variaciones de saldo: las bajadas son estimaciones de consumo y las subidas son aumentos detectados; no identifica viajes ni confirma recargas.
- Widget Android con el último saldo guardado. El widget no lee tarjetas NFC por sí mismo.
- Interfaz con textos, cifras y controles grandes.
- **Exportar una tarjeta a un archivo JSON**, incluyendo sus datos y el historial de lecturas.
- **Importar una copia JSON** en el mismo teléfono o en otro, fusionando el historial y evitando duplicados.
- Comprobación automática de nuevas versiones en GitHub Releases.

## Requisitos
- Android 8.0 (API 26) o posterior.
- Teléfono con NFC compatible con MIFARE Classic.
- La compatibilidad depende del hardware NFC del móvil y de la tarjeta.

## Copias de seguridad y privacidad
Los datos de las tarjetas y el historial se almacenan localmente. No se envían a servidores. Para conservarlos al cambiar de móvil o reinstalar, entra en **Tarjetas**, exporta cada tarjeta a JSON y guarda los archivos fuera del teléfono. Después podrás importarlos desde la misma sección.

El identificador interno de la tarjeta se utiliza para reconocerla, pero no se muestra en la interfaz.

## Descargar
Versión estable: **1.8.6**. [Descargar desde GitHub Releases](https://github.com/rubenseglop/conSaldoApp/releases).

## Actualizaciones
La aplicación consulta GitHub Releases al abrirse. Si hay una versión posterior, permite descargar el APK y abrir el instalador de Android. La instalación requiere confirmación del usuario. Android puede solicitar permiso para instalar aplicaciones desde esa fuente.

GitHub Actions compila y publica las versiones firmadas. Incrementa versionCode y versionName en app/build.gradle.kts para cada lanzamiento.

## Firma de publicación
conSaldo utiliza el certificado maestro común a las nueve aplicaciones Android. GitHub Actions accede a la clave privada mediante SIGNING_KEYSTORE_BASE64, KEYSTORE_PASSWORD, KEY_ALIAS y KEY_PASSWORD. El keystore y sus contraseñas no deben guardarse en el repositorio. Conserva una copia de seguridad privada y segura de la clave maestra.

## Compilar
Con JDK 17, Android SDK y Gradle:

~~~bash
gradle :app:assembleDebug
~~~

APK de depuración: app/build/outputs/apk/debug/app-debug.apk.

## Licencia

Este proyecto se distribuye bajo la **Apache License 2.0**. Consulta el archivo [LICENSE](LICENSE) para ver el texto completo.

Copyright 2026 rubenseglop.
