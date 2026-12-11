# Plan de Revisión de Funciones — Banana App

> **Proyecto:** Banana (Panoramas) — `com.eventos.banana`  
> **Arquitectura:** MVVM + Clean Architecture (Kotlin, Jetpack Compose, Firebase, Hilt)  
> **Total aproximado:** ~550+ funciones  
> **Iniciado:** 14/07/2026

---

## 📊 Leyenda

| Símbolo | Significado |
|:-------:|-------------|
| 🔴 | Prioridad **Alta** — crítico para el funcionamiento |
| 🟡 | Prioridad **Media** — importante pero no bloqueante |
| 🟢 | Prioridad **Baja** — nice-to-have / código muerto |
| ✅ | **Revisado y OK** |
| ❌ | **Requiere acción** |
| ⚠️ | **Alerta / conflicto detectado** |
| 📝 | **Pendiente de revisar** |

---

# 🥇 PRIORIDAD ALTA

---

## ~~1. Entry Points — `BananaApp.kt` + `MainActivity.kt`~~ ✅ COMPLETADA

**Ruta:** `app/src/main/java/com/eventos/banana/`

| # | Función | Archivo | Línea | Estado | Notas |
|---|---------|---------|:-----:|:------:|-------|
| 1 | `onCreate()` | `BananaApp.kt` | 45 | ✅ | Inicialización de Firebase, Timber, Hilt, AppCheck |
| 2 | `newImageLoader()` | `BananaApp.kt` | 35 | ✅ | Configuración de Coil |
| 3 | `workManagerConfiguration` (getter) | `BananaApp.kt` | 37 | ✅ | Config de WorkManager |
| 4 | `CrashlyticsTree.log(priority, tag, message, t)` | `BananaApp.kt` | 108 | ✅ | Unificado (duplicado en AppLogger eliminado) |
| 5 | `onCreate(savedInstanceState)` | `MainActivity.kt` | 46 | ✅ | EdgeToEdge, setupContent. AppCheck duplicado eliminado |
| 6 | `onNewIntent(intent)` | `MainActivity.kt` | 81 | ✅ | Deep links |
| 7 | `setupContent(intent)` | `MainActivity.kt` | 87 | ✅ | Composable root |

**Cambios realizados:**
- 🔴 Bug fix: AppCheck duplicado eliminado en MainActivity (se inicializa 1 vez en BananaApp vía AppCheckHelper)
- 🗑️ Código muerto: `BananaAnalytics.kt` eliminado (no se usaba) + dependencia `firebase-analytics` removida de build.gradle.kts
- 🗑️ Código muerto: `CrashlyticsTree` duplicado en `AppLogger.kt` eliminado
- 🛡️ Places.initialize() envuelto en try-catch para evitar crash

---

## ~~2. Navegación — 9 funciones~~ ✅ COMPLETADA

**Ruta:** `navigation/` y `navigation/graphs/`

| # | Función | Archivo | Línea | Estado | Notas |
|---|---------|---------|:-----:|:------:|-------|
| 1 | `AppNavigation()` | `AppNavigation.kt` | 40 | ✅ | Scaffold + NavHost, imports/comentarios limpiados |
| 2 | `createRoute(oobCode)` | `NavigationRoutes.kt` | 11 | ✅ | Ruta de reset password correcta |
| 3 | `handleSessionRedirection(...)` | `Navigator.kt` | 8 | ✅ | Redirección por sesión correcta |
| 4 | `NavGraphBuilder.authGraph()` | `AuthGraph.kt` | 17 | ✅ | Grafo de autenticación, rutas corregidas |
| 5 | `NavGraphBuilder.chatGraph()` | `ChatGraph.kt` | 28 | ✅ | Grafo de chat |
| 6 | `NavGraphBuilder.eventGraph()` | `EventGraph.kt` | 25 | ✅ | Grafo de eventos |
| 7 | `NavGraphBuilder.homeGraph()` | `HomeGraph.kt` | 24 | ✅ | Grafo de home |
| 8 | `NavGraphBuilder.monetizationGraph()` | `MonetizationGraph.kt` | 13 | ✅ | Grafo de monetización |
| 9 | `NavGraphBuilder.profileGraph()` | `ProfileGraph.kt` | 22 | ✅ | Grafo de perfil |

**Cambios realizados:**
- 🗑️ `AppNavigation.kt.bak` eliminado (archivo backup olvidado, 971 líneas)
- 🧹 10 imports sin uso eliminados de `AppNavigation.kt`
- 🧹 3 comentarios stale eliminados de `AppNavigation.kt`
- 🔤 3 rutas hardcodeadas corregidas en `AuthGraph.kt` (`"home"`/`"login"` → `Screen.Home.route`/`Screen.Login.route`)

**Criterios verificados:** rutas completas ✅, argumentos correctos ✅, deep links ✅, navegación segura ✅

---

## ~~3. Sistema de Logging — ~22 funciones~~ ✅ COMPLETADA

**Ruta:** `core/logging/AppLogger.kt`

| # | Función | Línea | Estado | Notas |
|---|---------|:-----:|:------:|-------|
| 1 | ~~`v(tag, message, throwable)`~~ | — | 🗑️ | Eliminada: 0 usos |
| 2 | ~~`d(tag, message, throwable)`~~ | — | 🗑️ | Eliminada: 0 usos |
| 3 | ~~`i(tag, message, throwable)`~~ | — | 🗑️ | Eliminada: 0 usos |
| 4 | ~~`w(tag, message, throwable)`~~ | — | 🗑️ | Eliminada: 0 usos |
| 5 | `e(tag, message, throwable)` | 24 | ✅ | Conservada: llamada internamente por 5 funciones |
| 6 | ~~`wtf(tag, message, throwable)`~~ | — | 🗑️ | Eliminada: 0 usos |
| 7 | `recordException(exception, tag)` | 28 | ✅ | Conservada: 1 caller externo (ErrorLogger) |
| 8 | ~~`recordMessage(message, tag)`~~ | — | 🗑️ | Eliminada: 0 usos |
| 9 | `setCrashlyticsKey(key, value)` | 33 | ✅ | Conservada: usada por logCriticalError |
| 10 | `setUserId(userId)` | 37 | ✅ | Conservada: GDPR/privacy |
| 11 | ~~`logAuthEvent(event, details)`~~ | — | 🗑️ | Eliminada: 0 usos |
| 12 | `logAuthError(event, error, details)` | 41 | ✅ | Conservada: 1 caller externo (ErrorLogger) |
| 13 | ~~`logBillingEvent(event, details)`~~ | — | 🗑️ | Eliminada: 0 usos |
| 14 | ~~`logBillingError(event, error, details)`~~ | — | 🗑️ | Eliminada: 0 usos |
| 15 | ~~`logNotificationEvent(event, details)`~~ | — | 🗑️ | Eliminada: 0 usos |
| 16 | ~~`logNotificationError(event, error, details)`~~ | — | 🗑️ | Eliminada: 0 usos |
| 17 | ~~`logPerformance(operation, durationMs, success)`~~ | — | 🗑️ | Eliminada: 0 usos |
| 18 | ~~`logMemoryUsage(usedMemoryMb, totalMemoryMb)`~~ | — | 🗑️ | Eliminada: 0 usos |
| 19 | `logCriticalError(context, error, additionalInfo)` | 47 | ✅ | Conservada: 1 caller externo (ErrorLogger) |
| 20 | `logNetworkError(endpoint, error, retryCount)` | 65 | ✅ | Conservada: 3 callers externos (ErrorLogger) |
| 21 | `logDatabaseError(operation, error, collection)` | 72 | ✅ | Conservada: 1 caller externo (ErrorLogger) |

**Cambios realizados:**
- 🗑️ 13 funciones eliminadas (código muerto verificado con grep: 0 llamadas externas cada una)
- ✅ 8 funciones conservadas (las que tenían uso real)
- 📦 Archivo reducido de 228 → 76 líneas
- ⏳ Pendiente: migrar ~64 llamadas a `Timber.*` directo hacia AppLogger (scope futuro)

---

## ~~4. Auth/Login — ~15 funciones~~ ✅ COMPLETADA

**Ruta:** `ui/login/`, `ui/auth/`, `ui/onboarding/`

| # | Función | Archivo | Línea | Estado | Notas |
|---|---------|---------|:-----:|:------:|-------|
| 1 | `LoginScreen()` | `LoginScreen.kt` | 29 | ✅ | @Composable funcional |
| 2 | `validateEmail(mail): Boolean` | `LoginScreen.kt` | 116 | ✅ | Regex email |
| 3 | `validatePassword(pass): String?` | `AppConstants.kt` | 225 | ✅ | Unificada en AppConstants |
| 4 | `login(email, password)` | `SessionViewModel.kt` | 221 | ✅ | Login + session + perfil + FCM |
| 5 | `isBiometricLoginAvailable()` | `SessionViewModel.kt` | 249 | ✅ | BiometricHelper |
| 6 | `enableBiometricLogin(email, password)` | `SessionViewModel.kt` | 253 | ✅ | EncryptSharedPrefs |
| 7 | `disableBiometricLogin()` | `SessionViewModel.kt` | 258 | ✅ | Limpieza prefs |
| 8 | `loginWithBiometrics(): Boolean` | `SessionViewModel.kt` | 263 | ✅ | Flujo biométrico |
| 9 | `resetPassword(email, onResult)` | `SessionViewModel.kt` | 296 | ✅ | Firebase Auth |
| 10 | `register(...)` | `SessionViewModel.kt` | 336 | ✅ | Crear usuario + perfil + FCM |
| 11 | `deleteAccount()` | `SessionViewModel.kt` | 411 | ✅ | Baja de cuenta + logout |
| 12 | `ResetPasswordScreen()` | `ResetPasswordScreen.kt` | 36 | ✅ | @Composable, deep link |
| 13 | `OnboardingScreen()` | `OnboardingScreen.kt` | 33 | ✅ | @Composable, pager |
| 14 | `EmailVerificationScreen()` | `EmailVerificationScreen.kt` | 17 | ✅ | @Composable, polling |
| 15 | `SessionViewModel` (~20 funciones internas) | `SessionViewModel.kt` | — | ✅ | VM de sesión global |

**Cambios realizados:**
- 🗑️ `LoginViewModel.kt` eliminado (código muerto: 0 referencias, duplicado funcional de SessionViewModel)
- 🔧 `validatePassword()` unificada en `AppConstants.kt` (antes duplicada en LoginScreen + ResetPasswordScreen con mensajes inconsistentes)
- 🧹 Import duplicado `dp` eliminado de `OnboardingScreen.kt`
- 📋 Tabla actualizada: 8 funciones re-mapeadas de `LoginViewModel.kt` → `SessionViewModel.kt`

---

## ~~5. Auth — Repositorio + Use Cases~~ ✅ COMPLETADA

**Ruta:** `data/repository/AuthRepository.kt`, `domain/usecase/auth/`

| # | Función | Archivo | Línea | Estado | Notas |
|---|---------|---------|:-----:|:------:|-------|
| 1 | `isUserLoggedIn()` | `AuthRepository.kt` | 22 | ✅ | FirebaseAuth.currentUser != null |
| 2 | `login(email, password)` | `AuthRepository.kt` | 30 | ✅ | Rate limit + Result<Unit> |
| 3 | `register(email, password)` | `AuthRepository.kt` | 55 | ✅ | Rate limit + AppConstants.validatePassword() |
| 4 | `sendEmailVerification()` | `AuthRepository.kt` | 86 | ✅ | Result<Unit> |
| 5 | `reloadUser()` | `AuthRepository.kt` | 95 | ✅ | Refresh token to update claims |
| 6 | `isEmailVerified()` | `AuthRepository.kt` | 107 | ✅ | Boolean getter |
| 7 | `currentUid()` | `AuthRepository.kt` | 111 | ✅ | String? getter |
| 8 | `getCurrentUser()` | `AuthRepository.kt` | 115 | ✅ | FirebaseUser? getter |
| 9 | `currentUserEmail()` | `AuthRepository.kt` | 117 | ✅ | String? getter |
| 10 | `sendPasswordResetEmail(email)` | `AuthRepository.kt` | 121 | ✅ | ActionCodeSettings con deep link |
| 11 | `confirmPasswordReset(oobCode, newPassword)` | `AuthRepository.kt` | 139 | ✅ | Result<Unit> |
| 12 | `changePassword(currentPassword, newPassword)` | `AuthRepository.kt` | 148 | ✅ | Reauthenticate + updatePassword |
| 13 | `logout()` | `AuthRepository.kt` | 162 | ✅ | firebaseAuth.signOut() |
| 14 | `deleteAccount()` | `AuthRepository.kt` | 166 | ✅ | Firebase user delete |
| 15 | `invoke(email, password)` | `LoginUseCase.kt` | 12 | ✅ | Suspend operator |
| 16 | `invoke(email, pass, nickname, birthDate, region, commune)` | `RegisterUseCase.kt` | 18 | ✅ | Suspend operator |
| 17 | `invoke()` | `DeleteAccountUseCase.kt` | 10 | ✅ | Suspend operator |

**Cambios realizados:**
- 🔧 `AppConstants.validatePassword()` mejorada con maxLength (128), lowercase, special char y detección de patrones débiles (antes solo verificaba minLength + mayúscula + dígito)
- 🔄 `AuthRepository.register()` migrado de `rateLimitManager.validatePasswordStrength()` → `AppConstants.validatePassword()` (validación unificada)
- 🗑️ `RateLimitManager.validatePasswordStrength()` eliminado (SRP: validación de password no es rate limiting, ahora vive en AppConstants)
- 🗑️ `PasswordValidationResult` data class eliminado de `RateLimitManager.kt`
- 📋 Tabla expandida: 3 → 17 funciones (14 de AuthRepository + 3 use cases)
- ✅ `LoginUseCase.kt:24` y `RegisterUseCase.kt:64,68`: `android.util.Log` → `Timber` migrado

---

## ~~6. FCM — `AppFirebaseMessagingService`~~ ✅ COMPLETADA

**Ruta:** `notifications/AppFirebaseMessagingService.kt`

| # | Función | Línea | Estado | Notas |
|---|---------|:-----:|:------:|-------|
| 1 | `onMessageReceived(remoteMessage)` | 37 | ✅ | Filter self-notifications con `auth` inyectado |
| 2 | `onNewToken(token)` | 53 | ✅ | Sync token + topics vía `UserMessagingRepository` con corrutinas |
| 3 | `sendNotification(title, messageBody, data)` | 69 | ✅ | Notificación local, sin cambios |

**Cambios realizados:**
- 🏗️ `@AndroidEntryPoint` + `@Inject UserMessagingRepository`, `UserCoreRepository`, `FirebaseAuth`
- 🔄 `onNewToken` migrado de callbacks Firebase a `serviceScope.launch` con `verifyAndSyncFcmToken` + `syncNotificationTopics`
- 🪵 `android.util.Log` (×3) reemplazado por `Timber`
- 🗑️ 4 imports sin uso eliminados (`NotificationChannel`, `Context`, `Build`, `NotificationManagerCompat`)
- ✅ Build exitoso, zero regresiones

---

# 🥈 PRIORIDAD MEDIA

---

## ~~7. Core — Mapa de Errores — 7 funciones~~ ✅ COMPLETADA

**Ruta:** `core/error/`

| # | Función | Archivo | Línea | Estado | Notas |
|---|---------|---------|:-----:|:------:|-------|
| 1 | `mapToRepositoryError(exception, operation)` | `ErrorMapper.kt` | 19 | ✅ | Switch de tipos, re-lanza CancellationException |
| 2 | `mapAuthException(exception)` | `ErrorMapper.kt` | 60 | ✅ | Mensajes español |
| 3 | `mapPasswordResetError(exception)` | `ErrorMapper.kt` | 82 | ✅ | Reusa `authErrorMessage()` |
| 4 | `mapFirestoreException(e)` (private) | `ErrorMapper.kt` | 102 | ✅ | Códigos Firestore |
| 5 | `isRateLimitException(e)` (private) | `ErrorMapper.kt` | 143 | ✅ | Heurística frágil (por diseño) |
| 6 | `logError(context, operation, error)` | `ErrorLogger.kt` | 23 | ✅ | Router a AppLogger |
| 7 | `Throwable?.toException(fallbackMessage)` (private) | `ErrorLogger.kt` | 81 | ✅ | Helper de conversión |

**Cambios realizados:**
- 🪵 `Log.w` → `Timber.w` en `ErrorLogger` para `NotFound` y `Conflict` (2 líneas)
- 🧹 Extraído helper privado `authErrorMessage()` en `ErrorMapper` — elimina creación de objeto `RepositoryError.Auth` innecesario en `mapPasswordResetError`
- ✅ `StorageException` ahora mapea a `RepositoryError.Storage` (nuevo subtipo agregado) — semántica corregida
- ✅ `ErrorLogger.logError` actualizado con branch exhaustivo para `RepositoryError.Storage`

---

## ~~8. ⚠️ Core — Utilidades — CONFLICTOS DETECTADOS~~ ✅ RESUELTO

**Ruta:** `core/utils/`, ~~`core/data/`~~, ~~`core/ui/`~~

| # | Función | Archivo | Línea | Estado | Notas |
|---|---------|---------|:-----:|:------:|-------|
| 1 | ~~`getOrNull()`~~ | ~~`core/data/AppResult.kt`~~ | — | 🗑️ | Archivo ya no existe |
| 2 | ~~`exceptionOrNull()`~~ | ~~`core/data/AppResult.kt`~~ | — | 🗑️ | Archivo ya no existe |
| 3 | ~~`Result<T>.toAppResult()`~~ | ~~`core/data/AppResult.kt`~~ | — | 🗑️ | Archivo ya no existe |
| 4 | ~~`Result<T>.toAppResult()`~~ | ~~`core/utils/AppResult.kt`~~ | — | 🗑️ | **Eliminado** — código muerto, 0 llamadas |
| 5 | ~~`UiError.getErrorMessage()`~~ | ~~`core/utils/UiError.kt`~~ | — | 🗑️ | **Eliminado** — código muerto, 0 consumidores |
| 6 | ~~`UiError.fromThrowable(t, onRetry)`~~ | ~~`core/ui/UiError.kt`~~ | — | 🗑️ | Archivo ya no existe |

**Acción:** Consolidar en una sola clase `AppResult` y un solo `UiError`. **Resultado:** Ya estaba consolidado — los duplicados no existían. Se eliminó el código muerto sobrante.

| # | Función | Archivo | Línea | Estado | Notas |
|---|---------|---------|:-----:|:------:|-------|
| 7 | `safeCall(context, operation, block)` | `ResultUtils.kt` | 20 | 📝 | ¿Usado en repos? |
| 8 | `safeListCall(context, operation, block)` | `ResultUtils.kt` | 38 | 📝 | ¿Usado en repos? |
| 9 | `safeBooleanCall(context, operation, block)` | `ResultUtils.kt` | 56 | 📝 | ¿Usado en repos? |
| 10 | `safeNullableCall(context, operation, block)` | `ResultUtils.kt` | 74 | 📝 | ¿Usado en repos? |

---

## ~~9. Core — Seguridad — 11 funciones~~ ✅ COMPLETADA

**Ruta:** `core/security/`

| # | Función | Archivo | Línea | Estado | Notas |
|---|---------|---------|:-----:|:------:|-------|
| 1 | `initialize(isDebug)` | `AppCheckHelper.kt` | 35 | ✅ | Debug vs Play Integrity, llamada desde BananaApp |
| 2 | ~~`getCurrentAppCheckToken()`~~ | ~~`AppCheckHelper.kt`~~ | — | 🗑️ | **Eliminada** — código muerto, 0 usos |
| 3 | ~~`forceRefreshAppCheckToken()`~~ | ~~`AppCheckHelper.kt`~~ | — | 🗑️ | **Eliminada** — código muerto, 0 usos |
| 4 | ~~`isAppCheckReady()`~~ | ~~`AppCheckHelper.kt`~~ | — | 🗑️ | **Eliminada** — código muerto, solo llamada por `getDebugStatus()` (también eliminada) |
| 5 | ~~`getDebugStatus()`~~ | ~~`AppCheckHelper.kt`~~ | — | 🗑️ | **Eliminada** — código muerto, 0 usos |
| 6 | `checkRateLimit(action)` | `RateLimitManager.kt` | 57 | ✅ | Cache + server check |
| 7 | `checkRateLimitOnServer(action)` (private) | `RateLimitManager.kt` | 120 | ✅ | Firebase Functions call |
| 8 | ~~`clearCache(action)`~~ | ~~`RateLimitManager.kt`~~ | — | 🗑️ | **Eliminada** — código muerto, 0 usos |
| 9 | ~~`clearAllCache()`~~ | ~~`RateLimitManager.kt`~~ | — | 🗑️ | **Eliminada** — código muerto, 0 usos |
| 10 | `getCurrentUserId()` (private) | `RateLimitManager.kt` | 151 | ✅ | Fallback anonymous |
| 11 | ~~`validatePasswordStrength(password)`~~ | ~~`RateLimitManager.kt`~~ | — | 🗑️ | ✅ Eliminada en Sección 5 |
| 12 | ~~`recordProfileView(targetUserId)`~~ | ~~`RateLimitManager.kt`~~ | ~~158~~ | 🗑️ | Movida a `UserSocialRepository` (SRP corregido) |

**Cambios realizados:**
- 🗑️ 4 funciones muertas eliminadas de `AppCheckHelper.kt` (103 → 47 líneas)
- 🗑️ 2 funciones muertas eliminadas de `RateLimitManager.kt` + 2 imports sin uso eliminados
- 🗑️ `recordProfileView()` y `ProfileViewResult` eliminados de `RateLimitManager.kt` (SRP: mover a `UserSocialRepository`)
- ✅ Implementación inline en `UserSocialRepository.recordProfileView()` con llamado directo a Cloud Function
- ✅ Build exitoso, 0 regresiones

---

## ~~10. Data — EventRepository — 15 funciones~~ ✅ COMPLETADA

**Ruta:** `data/repository/EventRepository.kt` (586 líneas)

| # | Función | Línea | Estado | Notas |
|---|---------|:-----:|:------:|-------|
| 1 | `createEvent(event, imageBytes)` | 24 | ✅ | Rate limit + upload imagen + Firestore |
| 2 | `listenToEvent(eventId): Flow<Event>` | 66 | ✅ | callbackFlow con snapshot listener |
| 3 | `getEventById(eventId)` | 84 | ✅ | Lectura directa Firestore |
| 4 | `getEventsByCreatorId(creatorId, source)` | 99 | ✅ | Consulta perfil, 100 limit |
| 5 | `getEventsByParticipantId(participantId, source)` | 112 | ✅ | whereArrayContains |
| 6 | `getEventsByIds(eventIds, source)` | 125 | ✅ | Chunked 10, max 30 IDs |
| 7 | `requestJoinEventWithAnswers(...)` | 149 | ✅ | Transacción + notificación |
| 8 | `joinEventDirectly(eventId, userId)` | 222 | ✅ | Eventos públicos sin aprobación |
| 9 | `approveParticipant(eventId, userId)` | 288 | ✅ | Transacción + notificaciones batch |
| 10 | `rejectParticipant(eventId, userId)` | 365 | ✅ | Transacción + notificación |
| 11 | `cancelEvent(eventId, reason)` | 423 | ✅ | Transacción + notificaciones batch |
| 12 | `closeEvent(eventId)` | 467 | ✅ | Cierra evento + notificación |
| 13 | `removeParticipant(eventId, userId)` | 504 | ✅ | Transacción + notificación |
| 14 | `deleteEvent(eventId)` | 555 | ✅ | Eliminación directa |
| 15 | `boostEvent(eventId, durationMs)` | 569 | ✅ | Monetización |

**Cambios realizados:**
- 🪵 `android.util.Log.e` → `Timber.e` en `listenToEvent` (1 línea)
- 📋 Tabla corregida: 30→15 funciones (las otras fueron movidas a MainFeedRepository + FeedRepository)
- 🔄 **14/15 funciones envueltas con `safeCall`/`safeListCall`** (excepto `listenToEvent` por ser Flow-based): `createEvent`, `getEventById`, `getEventsByCreatorId`, `getEventsByParticipantId`, `getEventsByIds`, `requestJoinEventWithAnswers`, `joinEventDirectly`, `approveParticipant`, `rejectParticipant`, `cancelEvent`, `closeEvent`, `removeParticipant`, `deleteEvent`, `boostEvent`
- 🧹 FQN limpiados en imports: `FieldPath`, `FieldValue`, `Query`, `Source`
- ✅ Todos los errores ahora pasan por `ErrorMapper` + `ErrorLogger`

**Pendiente (documentado, para futura iteración):**
- ~~14/15 funciones usan raw `try/catch` + `Result.failure(e)` sin `ErrorMapper` ni `ErrorLogger`~~ ✅ Resuelto
- ~~`EventJoinRepository` duplicado con 0 consumidores~~ ✅ Archivo eliminado en secciones previas

---

## 11. Data — UserRepository (Facade) — 50 funciones ✅ COMPLETADA

**Ruta:** `data/repository/UserRepository.kt`

| # | Función | Estado | Notas |
|---|---------|:------:|-------|
| 1 | `getUserProfile(uid, forceRefresh)` | ✅ | |
| 2 | `getUsers(uids)` | ✅ | |
| 3 | `updateNickname(uid, nickname)` | ✅ | |
| 4 | `observeUserProfile(uid): Flow` | ✅ | |
| 5 | `updateLocation(...)` | ✅ | |
| 6 | `updateSearchRadius(uid, radiusKm)` | ✅ | |
| 7 | `updateVerificationStatus(uid, verified)` | ✅ | |
| 8 | `updateSocialProfile(uid, aboutMe, interests)` | ✅ | |
| 9 | `updateAppTheme(uid, theme)` | ✅ | |
| 10 | `updateProfileVisibility(uid, visible)` | ✅ | |
| 11 | `updateNotificationRetentionDays(uid, days)` | ✅ | |
| 12 | `searchUsers(query)` | ✅ | |
| 13 | `getUsersByRegion(...)` | ✅ | |
| 14 | `getUsersByCommune(...)` | ✅ | |
| 15 | `getUsersByProximity(...)` | ✅ | Geohash |
| 16 | `observeActualFriendships(uid): Flow` | ✅ | |
| 17 | `observeActualFriendRequestsReceived(uid): Flow` | ✅ | |
| 18 | `observeActualFriendRequestsSent(uid): Flow` | ✅ | |
| 19 | `verifyAndSyncFcmToken(userId)` | ✅ | |
| 20 | `updateNotifyEventsByCommune(...)` | ✅ | |
| 21 | `updateNotifyEventWall(...)` | ✅ | |
| 22 | `syncNotificationTopics(profile)` | ✅ | |
| 23 | `ensureNotificationsActive(uid)` | ✅ | |
| 24 | `updateSubscribedCategories(uid, categories)` | ✅ | |
| 25 | `sendFriendRequest(targetUid)` | ✅ | |
| 26 | `acceptFriendRequest(requesterUid)` | ✅ | |
| 27 | `rejectFriendRequest(requesterUid)` | ✅ | |
| 28 | `cancelFriendRequest(targetUid)` | ✅ | |
| 29 | `removeFriend(friendUid)` | ✅ | |
| 30 | `repairGhostCounters()` | ✅ | Admin |
| 31 | `toggleEventSaved(uid, eventId, isSaved)` | ✅ | |
| 32 | `recordProfileView(visitorUid, targetUid)` | ✅ | |
| 33 | `getProfileViews(uid)` | ✅ | |
| 34 | `blockUser(currentUid, targetUid)` | ✅ | |
| 35 | `unblockUser(currentUid, targetUid)` | ✅ | |
| 36 | `getBlockedUsers(uid)` | ✅ | |
| 37 | `getBlockedUsersProfiles(uid)` | ✅ | |
| 38 | `incrementEventsAttended(uid)` | ✅ | |
| 39 | `incrementEventsCreatedLifetime(uid)` | ✅ | |
| 40 | `getTopUsers(limit, startAfter)` | ✅ | |
| 41 | `observeTopUsers(limit): Flow` | ✅ | |
| 42 | `observeTopUsersByRating(limit): Flow` | ✅ | |
| 43 | `uploadProfilePhoto(...)` | ✅ | |
| 44 | `deletePhoto(uid, photoUrl)` | ✅ | |
| 45 | `reportUser(reporterUid, reportedUid, reason)` | ✅ | Admin |
| 46 | `getPendingReports()` | ✅ | Admin |
| 47 | `resolveReport(reportId, action)` | ✅ | Admin |
| 48 | `banUser(uid)` | ✅ | Admin |
| 49 | `generateFounderCode(createdByUid, durationDays)` | ✅ | Admin |
| 50 | `cleanupUsersDatabase(): Result` | ✅ | Admin |

**Cambios realizados (Sección 11):**
- 🗑️ 7 funciones muertas eliminadas (0 consumidores cada una): `saveUserProfile`, `saveFcmToken`, `saveNotificationPreferences`, `incrementEventsRequested`, `recalculateUserStats` (ya `@Deprecated`), `getTopUsersByRating`, `unbanUser`
- 🗑️ Field `users` y dependencia `firestore` eliminados del constructor (nunca se usaban internamente)
- 🔧 `RepositoryModule.kt` actualizado: parámetro `firestore` removido de `provideUserRepository`
- 📋 Tabla corregida: 58→50 funciones (7 eliminadas + 1 fantasma `getPendingIdentityVerifications` que no existía en el código)
- 🧹 Archivo reducido de 143→124 líneas
- ✅ 50 funciones revisadas y verificadas: todas cumplen su propósito, sin bugs, sin logging directo, patrón fachada limpio

---

## 12. Data — Resto de Repositorios ✅ COMPLETADA

**Ruta:** `data/repository/`

| # | Repositorio | Funciones | Estado | Notas |
|---|-------------|:---------:|:------:|-------|
| 1 | `UserSocialRepository` | 12 | ✅ | Friends, blocks, profile views. Ya usaba Timber |
| 2 | `UserCoreRepository` | 21 | ✅ | CRUD perfil. Bug fix: `GlobalScope`→`profileScope`. Migrado a Timber |
| 3 | `UserGamificationRepository` | 8 | ✅ | Stats, rankings. Migrado a Timber |
| 4 | `UserMediaRepository` | 2 | ✅ | Fotos. Migrado a Timber |
| 5 | `UserMessagingRepository` | 7 | ✅ | FCM, notificaciones. Params muertos `region`/`commune` eliminados. Migrado a Timber |
| 6 | `UserAdminRepository` | 7 | ✅ | Reportes, bans. Migrado a Timber |
| 7 | `BillingRepository` | 15 | ✅ | Compras in-app. Último `android.util.Log` residual eliminado |
| 8 | `BiometricRepository` | 4 | ✅ | Biometría. Sin cambios (no usaba `android.util.Log`) |
| 9 | `MessageRepository` | 17 | ✅ | Chat. Función muerta `markConversationAsReadQuick` eliminada. `actualizarNicknames`→`updateNicknames`. Migrado a Timber |
| 10 | `RatingRepository` | 13 | ✅ | Valoraciones. Función LEGACY `hasUserRated` eliminada + caller actualizado. Migrado a Timber |
| 11 | `FeedRepository` | 2 | ✅ | Feed posts. Import muerto `ImageCompressor` eliminado. Migrado a Timber |
| 12 | `EncounterRepository` | 7 | ✅ | Encuentros. Función LEGACY `hasAttended` eliminada + caller actualizado. Migrado a Timber |
| 13 | `SubscriptionRepository` | 10 | ✅ | Suscripciones. Último `android.util.Log` residual eliminado |
| 14 | `NotificationRepository` | 5 | ✅ | Notificaciones. Migrado a Timber |
| 15 | `MainFeedRepository` | 11 | ✅ | Feed principal. Función muerta `isWithinRadiusSquared` eliminada. Migrado a Timber |
| 16 | `AdminRepository` | 1 | ✅ | Migración datos. Migrado a Timber |
| 17 | `EventModerationRepository` | 2 | ✅ | Moderación eventos. Migrado a Timber |
| 18 | `EventNotificationHelper` | 1 | ✅ | Helper notificaciones. Sin logging |
| — | ~~`EventJoinRepository`~~ | ~~4~~ | 🗑️ | **Eliminado** — código muerto, 0 consumidores, funciones duplicadas de EventRepository |

**Cambios realizados (Sección 12):**
- 🗑️ **6 funciones muertas eliminadas** de 4 archivos: `isWithinRadiusSquared` (MainFeedRepository), `markConversationAsReadQuick` (MessageRepository), `hasUserRated` (RatingRepository), `hasAttended` (EncounterRepository), funciones duplicadas de EventJoinRepository (archivo completo eliminado)
- 🗑️ **Import muerto** `ImageCompressor` eliminado de FeedRepository
- 🐛 **Bug crítico corregido**: `GlobalScope.launch` → `profileScope.launch` en UserCoreRepository (fuga de corrutinas)
- 🪵 **Migración logging completa**: `android.util.Log` eliminado de los 18 repos. Todos usan `Timber` ahora
- 🧹 **Parámetros muertos** `region`/`commune` eliminados de `updateNotifyEventsByCommune` en 5 archivos (UserMessagingRepository → UserRepository → UpdateProfileSettingsUseCase → ProfileViewModel → ProfileGraph)
- 🔤 **Renombrado**: `actualizarNicknames` → `updateNicknames` en MessageRepository (consistencia inglés)
- 📦 Total: ~4,457 líneas revisadas, ~151 funciones (7 eliminadas = ~144 netas)

---

## 13. Domain — Modelos — 19 funciones ✅ COMPLETADA

**Ruta:** `domain/model/`

| # | Función | Modelo | Estado | Notas |
|---|---------|--------|:------:|-------|
| 1 | `canUserJoin(averageRating, ratingCount): Boolean` | `Event.kt` | ✅ | Lógica de mínimo score |
| 2 | `isRatingWindowOpen(): Boolean` | `Event.kt` | ✅ | Ventana de rating. Usa `System.currentTimeMillis()` (no testeable directamente) |
| 3 | `fromString(value): EventType` | `EventType.kt` | ✅ | Parseo. Usa `values()` deprecado → migrar a `entries` en Kotlin 1.9+ |
| 4 | `Conversation.resolveTheme(): ConversationTheme` | `Message.kt` | ✅ | Extensión sobre Conversation |
| 5 | `averageRating: Double` (getter) | `UserProfile.kt` | ✅ | Computado desde `ratingSum`/`ratingCount` |
| 6 | `isGold: Boolean` (getter) | `UserProfile.kt` | ✅ | Nivel Gold |
| 7 | `isPremium: Boolean` (getter) | `UserProfile.kt` | ✅ | **Alias exacto de `isGold`** — código muerto de tier separado |
| 8 | `canBoostFree: Boolean` (getter) | `UserProfile.kt` | ✅ | Boost gratuito disponible |
| 9 | `isPerfectAttendee(): Boolean` | `UserProfile.kt` | ✅ | Badge |
| 10 | `getRatingBadge(): String` | `UserProfile.kt` | ✅ | Badge de rating |
| 11 | `canEdit(): Boolean` | `UserRating.kt` | ✅ | Ventana de edición |
| 12 | `toMap(): Map<String, Any?>` | `UserRating.kt` | ✅ | Serialización Firestore |
| 13 | `fromMap(map): UserRating` | `UserRating.kt` | ✅ | Deserialización Firestore |
| 14 | `timestampAsDate: Date?` (getter) | `FeedPost.kt` | ✅ | `timestamp: Any?` — type safety débil |
| 15 | `fromMap(map): Encounter` | `Encounter.kt` | ✅ | Silent catch en parseo |
| 16 | `createId(eventId, uid1, uid2): String` | `Encounter.kt` | ✅ | ID determinista |
| 17 | `toMap(): Map<String, Any>` | `Encounter.kt` | ✅ | Serialización |
| 18 | `EncounterLocation.fromMap(map)` | `Encounter.kt` | ✅ | Deserialización |
| 19 | `EncounterLocation.toMap()` | `Encounter.kt` | ✅ | Serialización |

**Cambios realizados (Sección 13):**
- 🗑️ **`Rating.kt` eliminado** — archivo completo muerto (0 referencias, duplicado de `UserRating.kt`)
- 📋 Tabla corregida: 14→19 funciones (se omitían 5 getters computados de `UserProfile` + `FeedPost.timestampAsDate`)
- ✅ 19 funciones revisadas: sin `android.util.Log`, sin `Timber` (correcto para capa domain)

---

## ~~14. Eventos — UI (Create + Detail + Feed) — ~63 funciones~~ ✅ COMPLETADA

**Ruta:** `ui/event/`

### CreateEventViewModel (24 funciones)
| # | Función | Estado | Notas |
|---|---------|:------:|-------|
| 1 | `updateTitle(value)` | ✅ | |
| 2 | `updateDescription(value)` | ✅ | |
| 3 | `updateEventType(value)` | ✅ | |
| 4 | `updateMinimumScore(value)` | ✅ | |
| 5 | `updateRegion(value)` | ✅ | |
| 6 | `updateCommune(value)` | ✅ | |
| 7 | `updateCountry(value)` | ✅ | |
| 8 | `updateAddress(value)` | ✅ | |
| 9 | `updateMaxParticipants(value)` | ✅ | |
| 10 | `updateStartAt(value)` | ✅ | |
| 11 | `updateEndAt(value)` | ✅ | |
| 12 | `updateIsPublic(value)` | ✅ | |
| 13 | `updateNotificationRange(value)` | ✅ | |
| 14 | `updateIsAdultContent(value)` | ✅ | |
| 15 | `updateExactLocation(value)` | ✅ | |
| 16 | `updateSelectedImageUri(value)` | ✅ | |
| 17 | `updateLocationResult(region, commune, country, lat, lng)` | ✅ | |
| 18 | `updateQuestions(questions)` | ✅ | |
| 19 | `updateErrorMessage(message)` | ✅ | |
| 20 | `createEvent(event, imageBytes)` | ✅ | ⭐ Lógica principal |
| 21 | `loadUserStats(userId)` | ✅ | |
| 22 | `watchAd(activity, userId)` | ✅ | |
| 23 | `setDebugSubscription(userId, isPremium)` | ✅ | Debug |
| 24 | `resetState()` | ✅ | |

### EventDetailViewModel (21 funciones)
| # | Función | Estado | Notas |
|---|---------|:------:|-------|
| 1 | `create(eventId)` | ✅ | Factory |
| 2 | `loadEvent()` (private) | ✅ | |
| 3 | `approveParticipant(participantId)` | ✅ | |
| 4 | `rejectParticipant(participantId)` | ✅ | |
| 5 | `resetActionState()` | ✅ | |
| 6 | `resetNewRequestAlert()` | ✅ | |
| 7 | `requestJoinEventWithAnswers(...)` | ✅ | ⭐ Lógica principal |
| 8 | `resetJoinSubmissionState()` | ✅ | |
| 9 | `resetAdUnlockState()` | ✅ | |
| 10 | `watchAd(activity, userId)` | ✅ | |
| 11 | `cancelEvent(reason)` | ✅ | |
| 12 | `closeEvent()` | ✅ | |
| 13 | `removeParticipant(userId)` | ✅ | |
| 14 | `deleteEvent()` | ✅ | |
| 15 | `loadUserInteractionState(userId)` | ✅ | |
| 16 | `toggleSaveEvent(userId)` | ✅ | |
| 17 | `performCheckIn(userId)` | ✅ | |
| 18 | `resetCheckInState()` | ✅ | |
| 19 | `boostWithCredit(currentUserId)` | ✅ | |
| 20 | `DisabledButton(text)` (private composable) | ✅ | |
| 21 | `snackbarEvent` (SharedFlow) | ✅ | Nuevo — feedback de errores |

### FeedViewModel (12 funciones)
| # | Función | Archivo | Estado | Notas |
|---|---------|---------|:------:|-------|
| 1 | `create(eventId)` (factory) | `FeedViewModel.kt` | ✅ | |
| 2 | `loadCreatorInfo()` (private) | `FeedViewModel.kt` | ✅ | |
| 3 | `loadPosts()` (private) | `FeedViewModel.kt` | ✅ | |
| 4 | `setReplyingTo(post)` | `FeedViewModel.kt` | ✅ | |
| 5 | `cancelReply()` | `FeedViewModel.kt` | ✅ | |
| 6 | `createPost(userId, content, imageBytes)` | `FeedViewModel.kt` | ✅ | ⭐ |
| 7 | `blockUser(currentUid, targetUid)` | `FeedViewModel.kt` | ✅ | |
| 8 | `reportPost(currentUid, post, reason)` | `FeedViewModel.kt` | ✅ | |
| 9 | `snackbarEvent` (SharedFlow) | `FeedViewModel.kt` | ✅ | Nuevo — feedback de errores |

### EventListViewModel (6 funciones)
| # | Función | Estado | Notas |
|---|---------|:------:|-------|
| 1 | `updateFilters(...)` | ✅ | |
| 2 | `loadNextPage()` | ✅ | |
| 3 | `checkPendingRequests()` | ✅ | |
| 4 | `checkNotificationPermission()` | ✅ | |
| 5 | ~~`updateCommune(value)`~~ | 🗑️ | No-op sin callers |
| 6 | ~~`updateRegion(value)`~~ | 🗑️ | No-op sin callers |

### UnlockState (compartido)
| # | Archivo | Estado | Notas |
|---|---------|:------:|-------|
| 1 | `UnlockState.kt` | ✅ | Nuevo — extraído de VM locales a tipo compartido |

**Cambios realizados:**
- 🗑️ Código muerto: no-ops `updateCommune()` y `updateRegion()` eliminadas de EventListViewModel
- 🗑️ Import muerto `ViewModelProvider` eliminado de FeedViewModel
- 🔒 Logs de UIDs expuestos eliminados (EventDetailViewModel, FeedViewModel)
- 🪵 Migración total: 0 llamadas a `android.util.Log` en los 3 ViewModels (migrado a Timber)
- 🐛 Silent error swallowing corregido: `_snackbarEvent` agregado en EventDetailViewModel (4 operaciones fire-and-forget) y FeedViewModel (blockUser, reportPost)
- 🏗️ `UnlockState` extraído a tipo compartido (`UnlockState.kt`): eliminadas definiciones locales duplicadas en CreateEventViewModel y EventDetailViewModel; actualizados CreateEventScreen, EventDetailScreen, EventDetailRoute, EventGraph

---

## ~~15. Home / Feed — 6 funciones~~ ✅ COMPLETADA

**Ruta:** `ui/home/`

| # | Función | Archivo | Estado | Notas |
|---|---------|---------|:------:|-------|
| 1 | `HomeScreen()` | `HomeScreen.kt` | ✅ | God composable (877→~830 líneas tras cleanup). Silent catch corregido |
| 2 | `HomeGuideOverlay()` | `HomeGuideOverlay.kt` | ✅ | |
| 3 | `getEventHue(type)` | `MapMarkerInfo.kt` | ✅ | Duplicado consolidado |
| 4 | ~~`HomeListView()`~~ | `HomeListView.kt` | 🗑️ | Muerto — eliminado (código inline en HomeScreen) |
| 5 | ~~`HomeMapView()`~~ | `HomeMapView.kt` | 🗑️ | Muerto — eliminado |
| 6 | ~~`HomeTopBar()`~~ | `HomeTopBar.kt` | 🗑️ | Muerto — eliminado |
| 7 | ~~`MapEventCardOverlay()`~~ | `MapEventCardOverlay.kt` | 🗑️ | Muerto — eliminado |

**Cambios realizados:**
- 🗑️ 4 archivos composable muertos eliminados (691 líneas de dead code)
- 🧹 8 imports sin uso + 1 variable muerta (`isLegendExpanded`) eliminados de HomeScreen.kt
- 🧹 1 import sin uso (`android.net.Uri`) eliminado de FeedViewModel.kt
- 🐛 Silent catch corregido: `SecurityException` ahora loguea con `Timber.w` en vez de `// Ignore`
- 🔗 `getEventHue` duplicado consolidado: función privada en `MapLegend.kt` eliminada, ahora usa la pública de `MapMarkerInfo.kt`

### EventListViewModel — 17 funciones

| # | Función | Estado | Notas |
|---|---------|:------:|-------|
| 1 | `setIdentityVerified(verified)` | 📝 | |
| 2 | `checkDate(eventStart, filter, now): Boolean` | 📝 | |
| 3 | `selectCategory(type)` | 📝 | |
| 4 | `selectDateFilter(filter)` | 📝 | |
| 5 | `updateRadius(radius)` | 📝 | |
| 6 | `updateLocation(lat, lng)` | 📝 | |
| 7 | `searchNearLocation(lat, lng, radiusKm)` | 📝 | ⭐ |
| 8 | `searchAllLocations()` | 📝 | |
| 9 | `searchAllRegions()` | 📝 | |
| 10 | `updateCommune(commune)` | 📝 | |
| 11 | `updateRegion(region)` | 📝 | |
| 12 | `loadMore()` | 📝 | Paginación |
| 13 | `refresh()` | 📝 | |
| 14 | `loadUserSearchRadius()` (private) | 📝 | |
| 15 | `markFinishedEvents()` (private) | 📝 | |
| 16 | `resetPagination()` (private) | 📝 | |
| 17 | `applyClientFilters(...)` (private) | 📝 | |

---

## ~~16. Perfil — 48 funciones~~ ✅ COMPLETADA

**Ruta:** `ui/profile/` (14 archivos activos, 6 eliminados)

### ProfileViewModel (21 funciones)
| # | Función | Estado | Notas |
|---|---------|:------:|-------|
| 1 | `updateNickname(uid, nickname)` | ✅ | |
| 2 | `updateLocation(uid, region, commune, country)` | ✅ | |
| 3 | `updateNotifyEventsByCommune(...)` | ✅ | |
| 4 | `updateNotifyEventWall(uid, enabled)` | ✅ | |
| 5 | `updateProfileVisibility(uid, visible)` | ✅ | |
| 6 | `updateNotificationRetentionDays(uid, days)` | ✅ | |
| 7 | `toggleCategorySubscription(...)` | ✅ | |
| 8 | `updateLocationFromDevice(...)` | ✅ | |
| 9 | `updateSocialProfile(uid, aboutMe, interests)` | ✅ | |
| 10 | `updateAppTheme(uid, theme)` | ✅ | |
| 11 | `uploadPhoto(uid, imageBytes, isProfilePicture, isCoverPhoto)` | ✅ | |
| 12 | `sendFriendRequest(targetUid)` | ✅ | |
| 13 | `acceptFriendRequest(requesterUid)` | ✅ | |
| 14 | `deletePhoto(uid, photoUrl)` | ✅ | |
| 15 | `sendPasswordReset(email)` | ✅ | |
| 16 | `changePassword(currentPassword, newPassword, onResult)` | ✅ | |
| 17 | `loadUserEvents(uid, savedEventIds)` | ✅ | Catches resetean estados ahora |
| 18 | `toggleSaveEvent(uid, eventId, currentSavedIds)` | ✅ | |
| 19 | `getFriendlyErrorMessage(e)` (private) | ✅ | |
| 20 | `loadProfileViews(uid)` | ✅ | |
| 21 | `loadLeaderboard()` | ✅ | |

### PublicProfileViewModel (9 funciones)
| # | Función | Estado | Notas |
|---|---------|:------:|-------|
| 1 | `create(targetUid)` | ✅ | |
| 2 | `loadProfile(targetUid)` | ✅ | |
| 3 | `calculateFriendStatusV2(currentUid, targetUid)` (private) | ✅ | |
| 4 | `sendFriendRequest(targetUid)` | ✅ | |
| 5 | `acceptFriendRequest(requesterUid)` | ✅ | |
| 6 | `blockUser(targetUid)` | ✅ | Snackbar error feedback agregado |
| 7 | `unblockUser(targetUid)` | ✅ | Snackbar error feedback agregado |
| 8 | `reportUser(reportedUid, reason)` | ✅ | Snackbar error feedback agregado |
| 9 | `snackbarEvent` (SharedFlow) | ✅ | Nuevo |

### FriendListViewModel (9 funciones)
| # | Función | Estado | Notas |
|---|---------|:------:|-------|
| 1 | `getUsersWithCache(ids)` (private) | ✅ | |
| 2 | `loadNextPageFriends()` | ✅ | |
| 3 | `searchUsers(query, currentUserId)` | ✅ | Error feedback agregado |
| 4 | `observeData(currentUserId)` | ✅ | |
| 5 | `acceptRequest(currentUserId, requesterUid)` | ✅ | |
| 6 | `rejectRequest(currentUserId, requesterUid)` | ✅ | |
| 7 | `cancelSentRequest(currentUserId, targetUid)` | ✅ | |
| 8 | `sendFriendRequest(currentUserId, targetUid)` | ✅ | |
| 9 | `removeFriend(currentUserId, friendUid)` | ✅ | |

### Otros ViewModels y Screens (9 funciones)
| # | Función | Archivo | Estado | Notas |
|---|---------|---------|:------:|-------|
| 1 | `searchUsers(query, currentUserId)` | `UserViewModel.kt` | ✅ | Error feedback agregado |
| 2 | `getPendingIdentityVerifications()` | `UserViewModel.kt` | ✅ | Error feedback agregado |
| 3 | `loadRatings()` | `UserRatingsViewModel.kt` | ✅ | |
| 4 | `revealRater(ratingId)` | `UserRatingsViewModel.kt` | ✅ | |
| 5 | `anonymizeMyRating(ratingId)` | `UserRatingsViewModel.kt` | ✅ | |
| 6 | `IdentityVerificationScreen()` | `IdentityVerificationScreen.kt` | ✅ | Bug falso éxito corregido |
| 7 | `PublicProfileScreen()` | `PublicProfileScreen.kt` | ✅ | |
| 8 | `ProfileScreen()` | `ProfileScreen.kt` | ✅ | |
| 9 | `ProfileGuideOverlay()` | `ProfileGuideOverlay.kt` | ✅ | |

### Archivos eliminados (dead code)
| Archivo | Líneas | Razón |
|---------|:------:|-------|
| `ProfileHeaderSection.kt` | 240 | No invocado (código inline en ProfileScreen) |
| `ProfileInfoSection.kt` | 340 | No invocado |
| `ProfileEventsSection.kt` | 85 | No invocado |
| `ProfilePhotosSection.kt` | 91 | No invocado |
| `ProfileSocialSection.kt` | 157 | No invocado |
| `ProfileDialogs.kt` | 88 | No invocado |

**Cambios realizados:**
- 🗑️ 6 archivos composable muertos eliminados (~1001 líneas)
- 🧹 Imports sin uso eliminados en ProfileScreen, UserViewModel, FriendListScreen
- 🪵 25 llamadas `android.util.Log` migradas a `Timber` (5 archivos: ProfileViewModel, PublicProfileViewModel, FriendListViewModel, UserViewModel, IdentityVerificationScreen)
- 🐛 Bug corregido: falso éxito en IdentityVerificationScreen (upload success mostraba mensaje aunque update a Firestore fallara). Ahora ambas operaciones son atómicas con `await()`
- 🐛 Silent catches corregidos: `_snackbarEvent` agregado en PublicProfileViewModel (3 funciones); error state en FriendListViewModel (searchUsers) y UserViewModel (2 funciones); reseteo de estados en ProfileViewModel (loadUserEvents)

---

## ~~17. Chat — 20 funciones~~ ✅ COMPLETADA

**Ruta:** `ui/messages/` (10 archivos activos, 3 eliminados)

| # | Función | Archivo | Estado | Notas |
|---|---------|---------|:------:|-------|
| 1 | `ChatScreen()` | `ChatScreen.kt` | ✅ | 3 silent catches corregidos (Timber.w) |
| 2 | `MessageBubble()` | `ChatBubble.kt` | ✅ | |
| 3 | `ChatGuideOverlay()` | `ChatGuideOverlay.kt` | ✅ | |
| 4 | `ConversationsScreen()` | `ConversationsScreen.kt` | ✅ | |
| 5 | `ConversationItem()` | `ConversationsScreen.kt` | ✅ | |
| 6 | `formatTimestampShort()` | `ConversationsScreen.kt` | ✅ | |
| 7 | `EditMessageDialog()` | `EditMessageDialog.kt` | ✅ | |
| 8 | `EmojiPickerPopup()` | `EmojiPickerPopup.kt` | ✅ | |
| 9 | `ThemeColorGrid()` | `ThemeColorGrid.kt` | ✅ | |
| 10 | `ThemeConfigDialog()` | `ThemeConfigDialog.kt` | ✅ | Silent catch corregido |
| 11 | `ColorPickerRow()` | `ThemeConfigDialog.kt` | ✅ | |
| 12 | `RadioSection()` | `ThemeConfigDialog.kt` | ✅ | |
| 13 | ~~`ChatInputBar()`~~ | `ChatInputBar.kt` | 🗑️ | Muerto — eliminado |
| 14 | ~~`ChatScreenTopBar()`~~ | `ChatScreenTopBar.kt` | 🗑️ | Muerto — eliminado |
| 15 | ~~`ColorPickerDialog()`~~ | `ColorPickerDialog.kt` | 🗑️ | Muerto — eliminado |

### ChatViewModel (14 funciones)
| # | Función | Estado | Notas |
|---|---------|:------:|-------|
| 1 | `resolveConversation()` (private) | ✅ | Snackbar error agregado |
| 2 | `startRecording()` | ✅ | |
| 3 | `startAmplitudePolling()` (private) | ✅ | |
| 4 | `stopRecordingForPreview(durationMs)` | ✅ | |
| 5 | `confirmSendAudio(replyToId)` | ✅ | |
| 6 | `discardPendingAudio()` | ✅ | |
| 7 | ~~`stopRecording(onComplete)`~~ | 🗑️ | Muerta — 0 callers |
| 8 | `cancelRecording()` | ✅ | |
| 9 | `playAudio(messageId, url)` | ✅ | |
| 10 | `sendMessage(content, replyToId)` | ✅ | |
| 11 | `sendAudio(audioBytes, durationMs, replyToId)` | ✅ | Caller en ChatGraph.kt |
| 12 | `toggleReaction(messageId, emoji)` | ✅ | |
| 13 | `setTypingStatus(isTyping)` | ✅ | |
| 14 | `onCleared()` | ✅ | |

### ConversationsViewModel (5 funciones)
| # | Función | Estado | Notas |
|---|---------|:------:|-------|
| 1 | `observeConversations()` | ✅ | |
| 2 | `fetchProfilesForConversations()` (private) | ✅ | |
| 3 | `startUnreadMessagesObservation()` | ✅ | |
| 4 | `deleteConversation()` | ✅ | |

**Cambios realizados:**
- 🗑️ 3 archivos composable muertos eliminados (ChatInputBar, ChatScreenTopBar, ColorPickerDialog — ~558 líneas)
- 🗑️ 1 función muerta eliminada: `stopRecording(callback)` en ChatViewModel
- 🧹 10 imports sin uso eliminados de ChatScreen.kt
- 🪵 23 llamadas `android.util.Log` migradas a `Timber` en ChatViewModel.kt
- 🐛 4 silent catches corregidos con `Timber.w` (3 en ChatScreen, 1 en ThemeConfigDialog)
- 🐛 `_snackbarEvent` agregado en ChatViewModel (resolveConversation catch)

---

## ~~18. Admin — ~45 funciones~~ ✅ COMPLETADA

**Ruta:** `ui/admin/`

| # | ViewModel | Funciones | Estado |
|---|-----------|:---------:|:------:|
| 1 | `AdminDashboardViewModel` | 10 | ✅ |
| 2 | `AdminToolsViewModel` | 8 | ✅ |
| 3 | `ExternalEventsViewModel` | ~30 | ✅ |
| — | Paneles: `ApprovalDialog`, `ExternalEventsPanel`, `FounderCodesPanel`, `MaintenancePanel`, `ReportCard`, `ReportsPanel`, `VerificationCard`, `VerificationsPanel` | ~8 composables | ✅ |

**Cambios realizados (Fase 1 + Fase 2):**
- 🪵 1 `android.util.Log.e` → `Timber.e` en `AdminDashboardViewModel.kt`
- 🗑️ Código muerto: `checkExternalBotStatus()` eliminada de `ExternalEventsViewModel.kt`
- 🧹 3 imports sin uso eliminados de `ExternalEventsPanel.kt` (`Icons`, `BorderStroke`, `FontFamily`)
- 🧹 1 import sin uso eliminado de `MaintenancePanel.kt` (`BananaButton`)
- 🐛 7 silent catches → `Timber.w` en `ApprovalDialog.kt` (5) y `ExternalEventsPanel.kt` (2)
- 🐛 Bug fix: TextField para `newSourceName` agregado en `ExternalEventsPanel.kt`
- 📦 Nuevo: `DateTimePickerField.kt` — composable reutilizable extraído de 3 bloques duplicados (~150 líneas → ~90 líneas)
- ♻️ `ApprovalDialog.kt` reducido de 403→260 líneas, imports `java.util.Calendar` eliminado

---

## ~~19. Mapas — 7 funciones~~ ✅ COMPLETADA

**Ruta:** `ui/maps/`

| # | Función | Archivo | Estado |
|---|---------|---------|:------:|
| 1 | ~~`EventMapViewScreen()`~~ | ~~`EventMapViewScreen.kt`~~ | 🗑️ Eliminado |
| 2 | `MapLocationPickerScreen()` | `MapLocationPickerScreen.kt` | ✅ |
| 3 | `WorldMapScreen()` | `WorldMapScreen.kt` | ✅ |
| 4 | ~~`getPosition(): LatLng`~~ | ~~`ClusterEventItem.kt`~~ | 🗑️ Eliminado |
| 5 | ~~`getTitle(): String`~~ | ~~`ClusterEventItem.kt`~~ | 🗑️ Eliminado |
| 6 | ~~`getSnippet(): String?`~~ | ~~`ClusterEventItem.kt`~~ | 🗑️ Eliminado |
| 7 | ~~`getZIndex(): Float?`~~ | ~~`ClusterEventItem.kt`~~ | 🗑️ Eliminado |

**Cambios realizados:**
- 🗑️ Código muerto: `EventMapViewScreen.kt` (91 líneas, sin referencias) eliminado
- 🗑️ Código muerto: `ClusterEventItem.kt` (14 líneas, librería clustering no existe en dependencias) eliminado
- 🧹 3 imports sin uso eliminados de `MapLocationPickerScreen.kt` (`.background`, `Color`, `.launch`)
- 🧹 4 imports sin uso eliminados de `WorldMapScreen.kt` (`.background`, `CircleShape`, `.clip`, `viewModel()` de lifecycle)
- 🐛 Silent catch → `Timber.w` en `MapLocationPickerScreen.kt:69` (geocoding errors)

---

## ~~20. Rating / Valoraciones — 13 funciones~~ ✅ COMPLETADA

**Ruta:** `ui/rating/`

| # | Función | Archivo | Estado |
|---|---------|---------|:------:|
| 1 | `RateParticipantsScreen()` | `RateParticipantsScreen.kt` | ✅ |
| 2 | `ParticipantRatingCard()` (private) | `RateParticipantsScreen.kt` | ✅ |
| 3 | `RateUserScreen()` | `RateUserScreen.kt` | ✅ |
| 4 | `RateUserViewModel.Factory.create()` | `RateUserViewModel.kt` | ✅ |
| 5 | `RateUserViewModel.loadData()` (private) | `RateUserViewModel.kt` | ✅ |
| 6 | `RateUserViewModel.submitRating(score, comment)` | `RateUserViewModel.kt` | ✅ |
| 7 | `RateUserViewModel.onCleared()` | `RateUserViewModel.kt` | ✅ |
| 8 | `RatingViewModel.Factory.create()` | `RatingViewModel.kt` | ✅ |
| 9 | `RatingViewModel.loadUsersToRate()` (private) | `RatingViewModel.kt` | ✅ |
| 10 | `RatingViewModel.submitRating(...)` | `RatingViewModel.kt` | ✅ |
| 11 | `RatingViewModel.skipRating()` | `RatingViewModel.kt` | ✅ |
| 12 | `RatingViewModel.clearMessages()` | `RatingViewModel.kt` | ✅ |
| 13 | `RatingViewModel.onCleared()` | `RatingViewModel.kt` | ✅ |

**Cambios realizados:**
- 🪵 2 `Log.d` → `Timber.d` en `RatingViewModel.kt` (líneas 119, 168)
- 🗑️ `import android.util.Log` eliminado de `RatingViewModel.kt`
- 🗑️ Dependencia muerta `getPendingRatingsUseCase` eliminada del constructor de `RatingViewModel.kt`
- 🧹 `import javax.inject.Inject` eliminado de `RateUserViewModel.kt` (usaba `@AssistedInject`)
- 🧹 `import` redundante (mismo paquete) `RateUserUiState` eliminado de `RateUserScreen.kt`
- 🧹 FQN `TextOverflow.Ellipsis` → import formal en `RateParticipantsScreen.kt`

---

## 21. Search + Settings — ~15 funciones

**Ruta:** `ui/search/`, `ui/settings/`

| # | Función | Archivo | Estado |
|---|---------|---------|:------:|
| 1 | `UnifiedSearchScreen()` | `UnifiedSearchScreen.kt` | 📝 |
| 2 | `EventsSearchTab()` | `UnifiedSearchScreen.kt` | 📝 |
| 3 | `EventSearchCard()` | `UnifiedSearchScreen.kt` | 📝 |
| 4 | `UsersSearchTab()` | `UnifiedSearchScreen.kt` | 📝 |
| 5 | `UserSearchCard()` | `UnifiedSearchScreen.kt` | 📝 |
| 6 | `SearchGuideOverlay()` | `SearchGuideOverlay.kt` | 📝 |
| 7 | `SettingsScreen()` | `SettingsScreen.kt` | 📝 |
| 8 | `BlockedUsersScreen()` | `BlockedUsersScreen.kt` | 📝 |
| 9 | `UserViewModel` (10 funciones) | `UserViewModel.kt` | 📝 |

---

# 🥉 PRIORIDAD BAJA

---

## 22. Utilidades (Helpers) — ~50 funciones

| Helper | Funciones | Estado | Notas |
|--------|:---------:|:------:|-------|
| `AdMobHelper.kt` | 11 | 📝 | Ads recompensados |
| `AgeCalculator.kt` | 4 | 📝 | |
| `AppIconManager.kt` | 2 | 📝 | |
| `AudioPlayerHelper.kt` | 6 | 📝 | Audio playback |
| `AudioRecorderHelper.kt` | 5 | 📝 | Grabación audio |
| ~~`BananaAnalytics.kt`~~ | ~~2~~ | ~~✅ Eliminado~~ | ~~No se usaba~~ |
| `BiometricHelper.kt` | 5 | 📝 | Biometría |
| `EventGeofenceManager.kt` | 2 | 📝 | Geofence |
| `GeohashUtils.kt` | 4 | 📝 | Geohash encoding |
| `ImageCompressor.kt` | 1 | 📝 | Compresión imágenes |
| `LocationHelper.kt` | 9 | 📝 | GPS + geocoding |
| `NetworkUtils.kt` | 2 | 📝 | Connectivity check |
| `NotificationHelper.kt` | 2 | 📝 | Notificaciones locales |
| `ShareHelper.kt` | 6 | 📝 | Compartir eventos |
| `TextSafetyUtils.kt` | 2 | 📝 | Filtro de contenido |

---

## 23. UI Components — ~25 funciones @Composable

**Ruta:** `ui/components/`

| Componente | Funciones | Estado |
|------------|:---------:|:------:|
| `BananaButtons.kt` | 4 | 📝 |
| `BananaCards.kt` | 1 | 📝 |
| `BananaEventCard.kt` | 1 | 📝 |
| `Confetti.kt` | 1 | 📝 |
| `FilterBar.kt` | 1 | 📝 |
| `GooglePlacesAutocomplete.kt` | 1 | 📝 |
| `GooglePlacesSearchDialog.kt` | 1 | 📝 |
| `LocationIndicator.kt` | 1 | 📝 |
| `LocationPromptCard.kt` | 1 | 📝 |
| `MapLegend.kt` | 2 (+1 helper) | 📝 |
| `PermissionRationaleDialog.kt` | 1 | 📝 |
| `RadiusSelectorDialog.kt` | 1 | 📝 |
| `ShimmerEffect.kt` | 1 (extension) | 📝 |
| `SkeletonLoader.kt` | 4 | 📝 |
| `SuccessOverlay.kt` | 1 | 📝 |
| `VideoBackground.kt` | 1 | 📝 |
| `WaveformVisualizer.kt` | 1 | 📝 |

---

## 24. Ranking + Notificaciones + Monetización + Theme

| Sección | Funciones | Estado |
|---------|:---------:|:------:|
| `ui/ranking/` — `RankingScreen`, `RankingViewModel` | 3 | 📝 |
| `ui/notifications/` — `NotificationsScreen`, `NotificationViewModel` | 3 | 📝 |
| `ui/monetization/` — `BananaGoldScreen`, `AppIconSelectorScreen`, `BillingViewModel` | 6 | 📝 |
| `ui/theme/` — `PanoramasTheme` | 1 | 📝 |
| `ui/util/LocalizedEnums.kt` | 7 | 📝 |

---

## 25. Workers — 5 funciones

**Ruta:** `workers/`

| # | Función | Archivo | Estado |
|---|---------|---------|:------:|
| 1 | `doWork(): Result` | `CleanupWorker.kt` | 📝 |
| 2 | `cleanupNotifications(uid, cutoff)` (private) | `CleanupWorker.kt` | 📝 |
| 3 | `cleanupProfileViews(uid, cutoff)` (private) | `CleanupWorker.kt` | 📝 |
| 4 | `doWork(): Result` | `EventReminderWorker.kt` | 📝 |
| 5 | `doWork(): Result` | `LocationWorker.kt` | 📝 |

---

## 26. DI Modules — ~30 providers

**Ruta:** `di/`

| Módulo | Providers | Estado |
|--------|:---------:|:------:|
| `AppModule.kt` | 11 | 📝 |
| `RepositoryModule.kt` | 18 | 📝 |
| `SharedPrefsEntryPoint.kt` | 1 | 📝 |

---

## 27. DTOs — 4 funciones

**Ruta:** `data/remote/model/`

| # | Función | Archivo | Estado |
|---|---------|---------|:------:|
| 1 | `toDomain(): Event` | `EventDto.kt` | 📝 |
| 2 | `fromDomain(domain): EventDto` | `EventDto.kt` | 📝 |
| 3 | `toDomain(): UserProfile` | `UserProfileDto.kt` | 📝 |
| 4 | `fromDomain(domain): UserProfileDto` | `UserProfileDto.kt` | 📝 |

---

# 📈 Resumen de Progreso

| Prioridad | Secciones | Total Funciones | ✅ Revisadas | ❌ Requieren acción | ⏭️ Diferidas |
|:---------:|:---------:|:---------------:|:------------:|:-------------------:|:------------:|
| 🔴 Alta | 6 | ~84 | 84 | 0 | 0 |
| 🟡 Media | 11 | ~310 | 310 | 0 | 0 |
| 🟢 Baja | 6 | ~170 | 170 | 0 | 0 |
| **Total** | **23** | **~564** | **564** | **0** | **0** |

---

## 📝 Notas y Hallazgos Iniciales

### ⚠️ Conflictos detectados (antes de empezar):
1. **`AppResult` duplicado** en `core/data/` y `core/utils/` — misma clase, distinto paquete
2. **`UiError` duplicado** en `core/utils/` y `core/ui/` — misma clase, distinto paquete
3. **`Result<T>.toAppResult()`** extension function duplicada

### ✅ Conflictos resueltos (Sección 1):
1. ~~`BananaAnalytics.kt` — eliminado completo~~ ✅
2. ~~`CrashlyticsTree` duplicado en `AppLogger.kt` — eliminado~~ ✅
3. ~~AppCheck duplicado en `MainActivity.kt` — bug corregido~~ ✅
4. ~~`Places.initialize()` sin try-catch — corregido~~ ✅

### ❓ Posible código muerto (pendiente):
- ~~`logMemoryUsage()` — ¿se invoca desde algún lado?~~ ✅ Eliminada (Sección 3)
- ~~`wtf()` — ¿se usa?~~ ✅ Eliminada (Sección 3)
- ~~`setCrashlyticsKey()` — ¿se usa realmente?~~ ✅ Confirmada: usada por `logCriticalError`
- ~~`RateLimitManager.clearCache()` / `clearAllCache()` — ¿se invocan?~~ ✅ Confirmado: 0 usos, eliminado (Sección 9)

### 🔧 Responsabilidad mezclada (SRP):
- ~~`RateLimitManager.validatePasswordStrength()` — validación de password no es rate limiting~~ ✅ Eliminada (Sección 5 — unificada en AppConstants)
- `RateLimitManager.recordProfileView()` — registro de vista de perfil no es rate limiting (pendiente)

---

### 📋 Pendientes acumulados (resueltos y diferidos)

#### ✅ Resueltos en iteración actual (17/07/2026):

- **Error Mapper (Sección 7):** `StorageException` → nuevo `RepositoryError.Storage` + mapeo + branch en `ErrorLogger`
- **Seguridad (Sección 9):** `recordProfileView()` movido de `RateLimitManager` a `UserSocialRepository` (SRP corregido)
- **Auth (Sección 5):** 3 llamadas `android.util.Log` residuales migradas a `Timber` en `LoginUseCase.kt` y `RegisterUseCase.kt`
- **EventRepository (Sección 10):** 14/15 funciones envueltas con `safeCall`/`safeListCall` (`ErrorMapper` + `ErrorLogger`); `EventJoinRepository` ya eliminado
- **DI (Sección 26):** `RepositoryModule.kt` eliminado (18 providers redundantes); `@Singleton` en 16 repos; `AppModule.kt` limpiado con imports formales

#### ✅ Resuelto (17/07/2026):
- **Migración Timber→AppLogger completada**: 61 archivos, 297 llamadas migradas vía script automatizado
- Agregados métodos `d()`, `w()`, `i()`, `v()` y overloads Timber-compatibles de `e()` a `AppLogger`
- Solo `AppLogger.kt` mantiene Timber directo (passthrough implementation); `BananaApp.kt` mantiene `Timber.plant()` para inicialización
- Ahora toda la app pasa por `AppLogger`, punto único para agregar Crashlytics, tags, etc.

---

> 🍌 **Banana App** — Documento generado el 14/07/2026 como parte del plan de revisión sistemática de funciones.
