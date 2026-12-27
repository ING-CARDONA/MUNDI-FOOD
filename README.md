# MUNDI FOOD

Ecosistema gastronómico digital de **ARCUS** para descubrir restaurantes en Colombia: menús en COP, mapas OpenStreetMap, reseñas, favoritos, reservas, cuentas personales/empresa y panel de administración.

App Android nativa en **Kotlin + Jetpack Compose**, con **Firebase Auth / Cloud Firestore**, Room, DataStore y actualizaciones OTA desde GitHub Releases.

## Requisitos

- **JDK 21** (necesario para las pruebas con Robolectric SDK 36; JDK 17 también compila el APK)
- **Android SDK**: `platforms;android-36.1`, `build-tools;36.1.0`, `platform-tools`
- `local.properties` en la raíz con `sdk.dir=<ruta al Android SDK>` (ya generado en este entorno)
- `debug.keystore` en la raíz para las compilaciones debug (ya generado en este entorno)

En este equipo: JDK 21 en `C:\Users\joanb\AppData\Local\MundiFoodBuild\jdk-21.0.13.1+2` y SDK en `C:\Users\joanb\AppData\Local\Android\Sdk`. Puedes compilar con `.\build-debug.ps1`.

## Configuración de Firebase

Proyecto: `gen-lang-client-0143782458`
DatabaseId de Firestore: `ai-studio-android-mundifoo-ca00496a-d0e2-4e43-8d27-8ba1432836b7` (no es `(default)`; ya configurado en `firebase.json` y `firebase_applet_config.xml`).

1. `app/google-services.json` está incluido con la configuración real del proyecto (`project_number`, `project_id`, `storage_bucket`, `mobilesdk_app_id`, `package_name`, **API key** y clientes OAuth).
2. Activa **Firebase Authentication** (correo/contraseña y Google) y **Cloud Firestore** (base de datos `ai-studio-android-mundifoo-ca00496a-d0e2-4e43-8d27-8ba1432836b7`) en la consola de Firebase.
3. Publica las reglas de `firestore.rules` (o usa Firebase CLI: `firebase deploy --only firestore:rules`).
4. **Para el inicio de sesión con Google en compilaciones locales/OTA:** el `oauth_client` incluido está asociado al certificado SHA-1 de AI Studio (`aaded2ddb51576d2300500b0541d0d46401c0592`). El keystore compartido `ota.keystore` tiene el SHA-1 `D8:CA:40:84:9A:EE:F0:D0:60:DF:81:DA:EF:9F:CC:27:FA:BD:4E:6E`; regístralo en *Firebase Console → Project settings → Your apps → SHA certificate fingerprints* para que Google Sign-In funcione tanto en el APK local como en los publicados por GitHub Releases. El login con correo/contraseña no requiere este paso.

## Compilar en Windows

```powershell
$env:JAVA_HOME = 'C:\Users\joanb\AppData\Local\MundiFoodBuild\jdk-21.0.13.1+2'
$env:ANDROID_HOME = 'C:\Users\joanb\AppData\Local\Android\Sdk'
.\gradlew.bat :app:assembleDebug
```

El APK se genera en:

```
app\build\outputs\apk\debug\app-debug.apk
```

## Compilar pruebas unitarias

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

## Publicación automática (OTA)

El workflow `.github/workflows/android-ota-release.yml` compila el APK y publica un GitHub Release con `latest.json` en cada push a `main` que modifique archivos de Android. La app consulta automáticamente `ING-CARDONA/MUNDI-FOOD` al abrirse y muestra un diálogo para que el usuario **descargue e instale manualmente** la nueva versión (sin instalación silenciosa).

La firma es estable gracias a `ota.keystore` (incluido en el repo y usado tanto en local como en CI), de modo que las actualizaciones se instalan encima de la versión anterior sin desinstalar. **Este keystore es solo para pruebas/OTA directo; para Google Play debes usar `my-upload-key.jks`** con Play App Signing y desactivar el actualizador OTA en la variante de tienda.

Flujo para probar una actualización:
1. Instala el APK de un release en el móvil.
2. Haz un cambio en `app/`, haz commit y push a `main`.
3. Espera a que el workflow *Android OTA Release* publique el nuevo release (`versionCode` y `versionName` aumentan en 1).
4. Abre la app (o entra a **Perfil → Sistema → Buscar actualizaciones**): aparecerá el diálogo con las novedades y el botón de descarga e instalación manual.

## Página web de descargas (GitHub Pages)

La carpeta `docs/` contiene el sitio oficial de la app (`https://ing-cardona.github.io/MUNDI-FOOD/`): información del producto, guía de instalación, historial de versiones y botón de descarga siempre sincronizado con el último release.

Activación única en GitHub: **Settings → Pages → Build and deployment → Source: Deploy from a branch → Branch: `main`, Folder: `/docs` → Save**.

En cada publicación OTA, el workflow actualiza `docs/latest.json` y `docs/versions.json` con la nueva versión, notas, URL del APK y SHA-256, y hace commit en `main`; GitHub Pages refleja el cambio automáticamente, por lo que el botón de descarga se renueva cada vez que se actualiza un archivo de la app. El botón *«Ver página web de descargas»* del diálogo OTA de la app abre esta página (con respaldo al enlace directo del APK si no carga).
