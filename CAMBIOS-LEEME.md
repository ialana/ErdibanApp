# Cambios en esta copia de MoneyBuster

## 1. Librerías actualizadas

| Dependencia | Antes | Ahora |
|---|---|---|
| Kotlin | 2.2.0 | 2.3.20 |
| androidx.appcompat | 1.6.1 | 1.7.1 |
| androidx.core:core-ktx | 1.13.0 | 1.17.0 |
| androidx.recyclerview | 1.3.2 | 1.4.0 |
| androidx.swiperefreshlayout | 1.1.0 | 1.2.0 |
| androidx.work:work-runtime-ktx | 2.9.0 | 2.11.2 |
| com.google.android.material | 1.11.0 | 1.14.0 |
| com.google.code.gson | 2.10.1 | 2.14.0 |
| commons-codec | 1.16.0 | 1.22.0 |
| com.opencsv | 5.1 | 5.12.0 |
| desugar_jdk_libs | 2.0.4 | 2.1.5 |

Sin cambios: Gradle 8.14.4, AGP 8.13.2, compileSdk/targetSdk 36, minSdk 26, y las librerías
de Nextcloud (SSO, android-common, cert4android), zxing, code-scanner, exp4j y los selectores de color.

Se ha quitado el bloque `kotlinOptions {}` (obsoleto en Kotlin 2.2+); `jvmToolchain(21)` ya fija el target.

### Por qué no las versiones más nuevas de todo
- **appcompat 1.8.0 y core 1.18/1.19** exigen `compileSdk` 36.1, que requiere un AGP más reciente.
  Se han dejado en la última versión compatible con compileSdk 36.
- **work 2.12.0** se ha dejado en 2.11.2 por la misma prudencia (sin verificar sus requisitos de core).

## 1b. cert4android como módulo local
JitPack ya no sirve `com.github.bitfireAT:cert4android:7814052` (fallaba con "Could not find").
Se ha copiado el código de ese mismo commit (mayo 2022, GPLv3) en la carpeta `cert4android/`,
adaptado a AGP 8 (namespace, aidl, compileSdk 36), y la app lo usa con `implementation project(':cert4android')`.

## 2. Traducción al euskera
- `app/src/main/res/values-eu-rES/strings.xml`: las 357 cadenas + plurales.
- `fastlane/metadata/android/eu-ES/`: título y descripciones para la ficha de la tienda.
- Como el proyecto usa `generateLocaleConfig = true`, el euskera aparece automáticamente
  en Ajustes de Android → Apps → MoneyBuster → Idioma.

## 3. Cómo compilar (importante)

El proyecto tiene **verificación de dependencias** (`gradle/verification-metadata.xml`).
Al cambiar versiones, la primera compilación fallará con
"Dependency verification failed" hasta que regeneres ese archivo. Desde la raíz del proyecto:

```
./gradlew --write-verification-metadata pgp,sha256 --export-keys assembleNormalDebug
```

(En Windows: `gradlew.bat ...`.) Después compila normalmente en Android Studio:
**Build → Build App Bundle(s) / APK(s) → Build APK(s)**, variante `normalDebug` o `normalRelease`.

Si solo lo vas a compilar para ti y te da guerra, alternativa rápida: borrar
`gradle/verification-metadata.xml` y `gradle/verification-keyring.keys`.

Nota: el APK que compiles tendrá otra firma que el de F-Droid, así que Android no dejará
instalarlo encima; habrá que desinstalar la versión de F-Droid (exporta antes los proyectos locales)
o instalar la variante `dev` (`assembleDevDebug`), que tiene otro applicationId y convive con la original.
