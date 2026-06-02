# Feature Flag POC

POC comparativo de dos plataformas auto-hospedadas de feature flags — **Unleash** y **Flagsmith** — sobre Spring Boot 4 / Java 25. Demuestra tres patrones distintos de consumo de flags en código Java, evaluación por atributos (`plan`, `country`) sobre un repositorio real de usuarios, y experimentación básica con variantes.

## Qué se demuestra

- **2 proveedores** auto-hospedados con UI de administración (Unleash, Flagsmith) intercambiables por perfil de Spring.
- **3 patrones de consumo** en el código Java:
  1. **Enum estático estilo Togglz** — `AppFlag.X.isActive()`, cero DI en el sitio de consumo.
  2. **Strategy + router** — el servicio depende de una interfaz, un router `@Primary` consulta el flag y elige la implementación.
  3. **Inyección clásica de Spring** — el servicio inyecta `FeatureFlags` y construye el `EvalContext` explícitamente.
- **4 endpoints**, uno por escenario.
- **Repositorio real de usuarios** en H2 + JPA, separado del modelo de dominio mediante MapStruct.
- **Interceptor** que valida el header `x-user-id` en cada request y resuelve el `User` en un bean request-scoped.
- **Persistencia** en volúmenes Docker nombrados — los datos de Unleash y Flagsmith sobreviven a `docker compose down`.

## Requisitos

- Java 25 (el wrapper de Gradle descarga el toolchain si no está)
- Docker + Docker Compose v2

## Estructura del proyecto

```
src/main/java/com/khz/featureflagpoc/
├── controller/    Endpoints REST (uno por escenario)
├── service/       Lógica de aplicación; CheckoutRouter + checkout/ (estrategias)
├── model/         User y Plan — modelo de dominio puro (record + enum)
├── repository/    UserRepository (puerto) + UserRepositoryImpl (adapter)
├── persistence/   UserEntity (@Entity), UserJpaRepository, UserMapper (MapStruct), UserSeeder
├── web/           CurrentUserHolder, CurrentUserInterceptor, WebMvcConfig
└── flags/         FeatureFlags (puerto), EvalContext, AppFlag (registro),
                   Flags (accesor estático), FlagsInitializer
    ├── unleash/   Adapter + Configuration + Properties
    └── flagsmith/ Adapter + Configuration + Properties
```

Reglas de dependencia:
- `model/` no conoce Spring/JPA/MapStruct.
- `service/`, `controller/`, `web/` solo conocen el puerto `UserRepository` y `FeatureFlags`.
- `persistence/` es la única capa que importa anotaciones JPA y MapStruct.
- `flags/` es un slice de infraestructura vertical (puerto + accesores + adaptadores por proveedor).

## Usuarios pre-cargados

El `UserSeeder` inserta cuatro usuarios en H2 al arrancar:

| id | name | plan | country |
|---|---|---|---|
| alice | Alice | FREE | ES |
| bob | Bob | PRO | ES |
| carol | Carol | ENTERPRISE | US |
| dave | Dave | FREE | US |

Todo request debe enviar el header `x-user-id` con uno de estos identificadores. Si falta → 400. Si el usuario no existe → 404.

## Endpoints

| Endpoint | Patrón | Flag(s) | Comportamiento |
|---|---|---|---|
| `GET /greeting` | Enum estático | `friendly-greeting-enabled` | OFF → `"Hello {user}"` · ON → `"Hey {user}!"` |
| `GET /risky-feature` | Inyección clásica | `risky-feature-enabled` | OFF → 200 fallback seguro · ON → 500 (kill switch invertido) |
| `GET /checkout` | Strategy + router | `new-checkout-enabled` | OFF → `"legacy checkout..."` · ON → `"new checkout (v2)..."` |
| `GET /experiment` | Inyección clásica + variant | `experiment-variant` | Devuelve la variante asignada (`control` por defecto) |

## Cómo correrlo

### Con Unleash

```bash
./gradlew bootRun --args='--spring.profiles.active=unleash'
```

Spring Boot levanta automáticamente los contenedores `unleash-db` (Postgres) y `unleash`. Tras ~10 s la app está lista en `http://localhost:8080` y la UI de Unleash en `http://localhost:4242`.

Credenciales por defecto:
- Usuario: `admin`
- Contraseña: `unleash4all`

El token cliente `default:development.unleash-insecure-api-token` ya está pre-cargado en el contenedor mediante la env var `INIT_CLIENT_API_TOKENS` y coincide con el `application-unleash.yaml`. No hay paso manual para vincular la app al servidor.

#### Crear los flags en Unleash

En la UI, dentro del proyecto `Default`, crea cuatro feature toggles:

| Nombre | Tipo recomendado |
|---|---|
| `friendly-greeting-enabled` | Release |
| `risky-feature-enabled` | Kill switch |
| `new-checkout-enabled` | Release |
| `experiment-variant` | Experiment |

Para activar un flag: abre el flag → tarjeta `Development` → toggle `Enable`.

Para `experiment-variant`, añade variantes en la pestaña `Variants`:
- `control` con peso `50`
- `treatment` con peso `50`

Para evaluación basada en atributos, agrega un constraint a la estrategia:
- Context field: `plan` (o `country`)
- Operator: `IS_IN`
- Values: `enterprise`

### Con Flagsmith

```bash
./gradlew bootRun --args='--spring.profiles.active=flagsmith'
```

Spring Boot levanta `flagsmith-db` (Postgres) y `flagsmith` (Django). El primer arranque tarda ~30–60 s mientras corren las migraciones.

#### Setup inicial (una sola vez)

Flagsmith no trae credenciales por defecto — hay que registrar al primer admin desde la UI:

1. Abre `http://localhost:8000` y crea la cuenta (cualquier email/contraseña; los datos quedan en tu Postgres local).
2. Sigue el wizard: nombre de organización → nombre de proyecto → te lleva al entorno `Development`.
3. Ve a **SDK Keys** y copia la **Server-side environment key** (formato `ser.xxxxxxxx`).
   - Si la sección de Server-side está vacía, créala con "Create server-side environment key".
4. Pega esa clave en `src/main/resources/application-flagsmith.yaml`, reemplazando el placeholder.
5. Reinicia la app (`Ctrl-C` + el comando de `bootRun` otra vez — DevTools no detecta cambios en YAML por defecto sin `processResources`).

#### Crear los flags en Flagsmith

En **Features → Create Feature**:

| Nombre | Tipo |
|---|---|
| `friendly-greeting-enabled` | Boolean (off por defecto) |
| `risky-feature-enabled` | Boolean (off por defecto) |
| `new-checkout-enabled` | Boolean (off por defecto) |
| `experiment-variant` | Multivariate, control = `control`, variante `treatment` con peso 50% |

Para evaluación por segmento:
- **Segments → Create Segment** con regla `plan == enterprise`.
- En el flag, **Add segment override** apuntando al segmento.

## Probarlo

```bash
curl -H "x-user-id: alice"  http://localhost:8080/greeting
curl -H "x-user-id: carol"  http://localhost:8080/risky-feature
curl -H "x-user-id: bob"    http://localhost:8080/checkout
curl -H "x-user-id: carol"  http://localhost:8080/experiment

# Negativos
curl http://localhost:8080/greeting                      # 400 — falta header
curl -H "x-user-id: nobody" http://localhost:8080/greeting   # 404 — usuario desconocido
```

Después de cambiar el estado de un flag en la UI, espera el ciclo de polling del SDK (~15 s en ambos proveedores) antes de volver a probar.

## Colección de Insomnia

`insomnia-collection.json` en la raíz contiene todos los requests organizados por patrón. Importar con: **Insomnia → Application menu → Import/Export → Import Data → From File**.

## Consola de H2

Disponible en `http://localhost:8080/h2-console` mientras la app corre.

- JDBC URL: `jdbc:h2:mem:featureflagpoc`
- Usuario: `sa`
- Contraseña: en blanco

Ejecuta `SELECT * FROM users` para ver los cuatro usuarios sembrados.

## Persistencia

Los datos de Unleash y Flagsmith viven en volúmenes Docker nombrados:

- `feature-flag-poc_unleash-db-data`
- `feature-flag-poc_flagsmith-db-data`

Esto significa:
- `docker compose --profile <perfil> down` → mantiene los datos. Próximo `up` te devuelve exactamente al mismo estado (admin, proyecto, flags, segmentos).
- `docker compose --profile <perfil> down -v` → **borra los volúmenes**. Hay que rehacer todo el setup.
- `docker volume ls` lista los volúmenes nombrados.

La tabla `users` de la app vive en H2 in-memory y se re-siembra en cada arranque mediante el `UserSeeder` (idempotente).

## Patrones de consumo de flags

### Patrón 1 — Enum estático (Togglz-style)

Usado en `GreetingService`. El servicio no inyecta `FeatureFlags`; consulta `AppFlag.FRIENDLY_GREETING.isActive()`. El contexto del usuario fluye implícitamente a través de un bean `@RequestScope` (`CurrentUserHolder`) que el accesor estático `Flags` consulta en cada llamada.

**Cuándo usarlo:** toggles cosméticos, cambios de copy, banderas de log verbosity, flags con lógica trivial. No usar en código que necesites testear con flags variando — el estado estático complica los mocks.

### Patrón 2 — Strategy + router

Usado en `CheckoutService` + `CheckoutRouter`. El servicio depende de la interfaz `Checkout`; existen dos implementaciones (`LegacyCheckout`, `NewCheckout`). El `CheckoutRouter` (anotado `@Primary`) es el único componente que consulta el flag y elige la implementación. El servicio no sabe que existen flags.

**Cuándo usarlo:** dark launches de comportamiento significativo, A/B de dos implementaciones reales (nuevo procesador de pagos, motor v2 de pricing). Vale la pena el costo de las interfaces solo cuando las variantes son no triviales.

### Patrón 3 — Inyección clásica de Spring

Usado en `RiskyFeatureService` y `ExperimentService`. El servicio inyecta `FeatureFlags` + `UserRepository` y construye `EvalContext.fromUser(user)` explícitamente. Es el patrón ortodoxo de Spring.

**Cuándo usarlo:** por defecto. Kill switches, circuit breakers, checks de entitlements, cualquier evaluación que se vaya a testear con estados variados de flag. Es el más explícito y testeable.

## Notas de comparación

| | Unleash | Flagsmith |
|---|---|---|
| Setup inicial admin | Credenciales por defecto (`admin`/`unleash4all`) | Registro manual desde UI |
| Token cliente para la app | Pre-cargado vía `INIT_CLIENT_API_TOKENS` | Generado por UI tras crear environment, copiar manualmente |
| Tiempo desde `up` hasta primer evaluación útil | ~1 minuto | ~5 minutos |
| Modelo de variantes | Variants tab en el flag, sólo activa con flag enabled | Multivariate feature con valor de control + variantes |
| Targeting por atributos | Constraints inline o Segments reutilizables | Segment overrides por flag |
| Footprint operacional | Postgres + Node | Postgres + Django |
| SDK Java | `io.getunleash:unleash-client-java` — más maduro de los dos | `com.flagsmith:flagsmith-java-client` — funcional, releases más lentos |

## Build y verificación

```bash
./gradlew compileJava          # solo compila
./gradlew build                # compila + tests + jar
./gradlew bootRun --args='...' # arranca la app
```
