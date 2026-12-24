# MUNDI FOOD

Ecosistema gastronómico digital de **KRAKEN INDUSTRIES** para descubrir restaurantes en Colombia: menús en COP, mapas OpenStreetMap, reseñas, favoritos, reservas, cuentas personales/empresa y panel de administración.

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
4. **Para el inicio de sesión con Google en compilaciones locales:** el `oauth_client` incluido está asociado al certificado SHA-1 de AI Studio (`aaded2ddb51576d2300500b0541d0d46401c0592`). El `debug.keystore` local genera otro SHA-1 (`7A:5B:B5:99:80:AC:2E:ED:33:B3:18:67:C7:7E:C6:CF:D5:B6:C7:FB`); regístralo en *Firebase Console → Project settings → Your apps → SHA certificate fingerprints* si quieres probar Google Sign-In con este APK. El login con correo/contraseña no requiere este paso.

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

El workflow `.github/workflows/android-ota-release.yml` compila el APK y publica un GitHub Release con `latest.json` en cada push a `main` que modifique archivos de Android. La app consulta ese release para ofrecer actualizaciones.
