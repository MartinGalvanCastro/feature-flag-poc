# Feature Flag POC

POC comparativo de dos plataformas auto-hospedadas de feature flags — **Unleash** y **Flagsmith** — sobre Spring Boot 4 / Java 25. Demuestra tres patrones distintos de consumo de flags en código Java, evaluación por atributos (`plan`, `country`) sobre un repositorio real de usuarios, y experimentación básica con variantes.

## Qué se demuestra

- **Librería reutilizable** (`:feature-flags`) que encapsula toda la infraestructura de flags como un starter de Spring Boot, agnóstica del proveedor y del dominio de la app.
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

El proyecto es un build Gradle multi-módulo con dos módulos:

```
feature-flag-poc/
├── settings.gradle              include 'feature-flags', 'app'
├── build.gradle                 configuración compartida (toolchain Java 25, repos)
├── compose.yaml                 infraestructura de dev (Unleash + Flagsmith)
│
├── feature-flags/               ← LIBRERÍA reutilizable (Spring Boot starter)
│   └── src/main/java/com/khz/featureflag/
│       ├── spi/                 FeatureFlags (puerto), EvalContext, ContextProvider, NoOpFeatureFlags
│       ├── Flags.java           accesor estático
│       ├── autoconfigure/       FeatureFlagsAutoConfiguration + FlagsInitializer
│       ├── unleash/             Adapter + Configuration + Properties
│       └── flagsmith/           Adapter + Configuration + Properties
│   └── src/main/resources/META-INF/spring/...AutoConfiguration.imports
│
└── app/                         ← APLICACIÓN POC (consume la librería)
    └── src/main/java/com/khz/featureflagpoc/
        ├── controller/          Endpoints REST (uno por escenario)
        ├── service/             Lógica de aplicación; CheckoutRouter + checkout/ (estrategias)
        ├── model/               User y Plan — modelo de dominio puro (record + enum)
        ├── repository/          UserRepository (puerto) + UserRepositoryImpl (adapter)
        ├── persistence/         UserEntity (@Entity), UserJpaRepository, UserMapper, UserSeeder
        ├── web/                 CurrentUserHolder, CurrentUserInterceptor, WebMvcConfig,
        │                        UserContextProvider (implementa el SPI de la librería)
        └── flags/               AppFlag (registro de flags específico de la app)
```

Reglas de dependencia:
- **`app` → `feature-flags`, nunca al revés.** La librería no conoce el modelo de dominio de la app.
- `model/` no conoce Spring/JPA/MapStruct.
- `service/`, `controller/`, `web/` solo conocen el puerto `UserRepository` y el SPI `FeatureFlags`.
- `persistence/` es la única capa que importa anotaciones JPA y MapStruct.
- La librería expone un SPI (`FeatureFlags` + `EvalContext` + `ContextProvider`) y trae los adaptadores por proveedor; se auto-configura vía Spring Boot.

## Arquitectura de la solución

La capacidad de feature flags vive en una **librería independiente y agnóstica del proveedor** (`:feature-flags`), empaquetada como un *starter* de Spring Boot. La aplicación depende de ella, no al contrario.

```mermaid
flowchart TB
    subgraph app["app · com.khz.featureflagpoc"]
        ctrl["Controllers"]
        svc["Services"]
        appflag["AppFlag (registro de flags)"]
        router["CheckoutRouter"]
        ucp["UserContextProvider"]
    end

    subgraph lib["feature-flags · com.khz.featureflag (Spring Boot starter)"]
        flags["Flags (facade estático)"]
        spi["FeatureFlags (SPI)"]
        cp["ContextProvider (SPI)"]
        un["UnleashAdapter · @Profile unleash"]
        fs["FlagsmithAdapter · @Profile flagsmith"]
        noop["NoOpFeatureFlags · @Profile default"]
    end

    unleash[("servidor Unleash")]
    flagsmith[("servidor Flagsmith")]

    ctrl --> svc
    svc -->|"Patrón 1"| appflag
    svc -->|"Patrón 2"| router
    svc -->|"Patrón 3: inyecta"| spi
    router --> appflag
    appflag --> flags
    flags --> spi
    flags -. "contexto ambiente" .-> cp
    ucp -. "implements" .-> cp
    spi --> un
    spi --> fs
    spi --> noop
    un --> unleash
    fs --> flagsmith
```

**Inversión de dependencias en tiempo de ejecución** — la librería pide el contexto a la app, nunca al revés:

```mermaid
sequenceDiagram
    participant C as Controller / Service
    participant F as Flags (librería)
    participant CP as UserContextProvider (app)
    participant A as Adapter (Unleash/Flagsmith)
    participant P as Servidor del proveedor

    C->>F: AppFlag.X.isActive()
    F->>CP: currentContext()
    CP-->>F: EvalContext(userId, {plan, country})
    F->>A: isEnabled(key, ctx)
    A->>P: evaluación con atributos
    P-->>A: resultado
    A-->>F: boolean
    F-->>C: boolean
```

Tres decisiones de diseño sostienen esta arquitectura:

- **Inversión de dependencias vía `ContextProvider`.** La librería evalúa flags contra un `EvalContext` (un `userId` + atributos), pero **no sabe qué es un `User`**. El `Flags` estático pide el contexto ambiente a un `ContextProvider`; la app implementa ese SPI en `UserContextProvider`, traduciendo su `User` request-scoped a atributos (`plan`, `country`). Así la flecha de dependencia apunta siempre `app → librería`.
- **Auto-configuración (estilo starter).** Como la librería vive en un paquete distinto al `@SpringBootApplication` de la app, el component-scan no la alcanza. En su lugar, `FeatureFlagsAutoConfiguration` se registra vía `META-INF/spring/...AutoConfiguration.imports` y selecciona **exactamente un** adaptador según el perfil de Spring (`unleash`, `flagsmith`, o `default` → NoOp).
- **Config del proveedor dentro de la librería.** Los valores de conexión (URLs, app-name, token de dev) son *defaults* en los `@ConfigurationProperties` de la librería (`@DefaultValue`), igual que `spring.data.redis.*`. La app solo aporta lo que es genuinamente suyo: el secreto `environment-key` de Flagsmith y el binding de docker-compose. Su `application.yaml` no se ensucia con config de cada proveedor.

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
./gradlew :app:bootRun --args='--spring.profiles.active=unleash'
```

Spring Boot levanta automáticamente los contenedores `unleash-db` (Postgres) y `unleash`. Tras ~10 s la app está lista en `http://localhost:8080` y la UI de Unleash en `http://localhost:4242`.

Credenciales por defecto:
- Usuario: `admin`
- Contraseña: `unleash4all`

El token cliente `default:development.unleash-insecure-api-token` ya está pre-cargado en el contenedor mediante la env var `INIT_CLIENT_API_TOKENS` y coincide con el *default* que trae la librería `:feature-flags` (`UnleashProperties`). No hay paso manual para vincular la app al servidor.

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
./gradlew :app:bootRun --args='--spring.profiles.active=flagsmith'
```

Spring Boot levanta `flagsmith-db` (Postgres) y `flagsmith` (Django). El primer arranque tarda ~30–60 s mientras corren las migraciones.

#### Setup inicial (una sola vez)

Flagsmith no trae credenciales por defecto — hay que registrar al primer admin desde la UI:

1. Abre `http://localhost:8000` y crea la cuenta (cualquier email/contraseña; los datos quedan en tu Postgres local).
2. Sigue el wizard: nombre de organización → nombre de proyecto → te lleva al entorno `Development`.
3. Ve a **SDK Keys** y copia la **Server-side environment key** (formato `ser.xxxxxxxx`).
   - Si la sección de Server-side está vacía, créala con "Create server-side environment key".
4. Aporta esa clave a la app (es un secreto por-usuario, vive del lado de la app, no de la librería). Cualquiera de estas opciones:
   - Editar `app/src/main/resources/application.yaml`, documento del perfil `flagsmith`, propiedad `featureflags.flagsmith.environment-key`.
   - O pasarla por env var: `FEATUREFLAGS_FLAGSMITH_ENVIRONMENT_KEY=ser.xxxx`.
   - O por argumento: `--args='--spring.profiles.active=flagsmith --featureflags.flagsmith.environment-key=ser.xxxx'`.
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

Usado en `RiskyFeatureService` y `ExperimentService`. El servicio inyecta `FeatureFlags` + `UserRepository` y construye el contexto explícitamente con `UserContextProvider.fromUser(user)`. Es el patrón ortodoxo de Spring.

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
./gradlew :feature-flags:build      # compila + empaqueta la librería (jar normal, sin bootJar)
./gradlew :app:build                # compila la app contra la librería + tests
./gradlew build                     # build completo de ambos módulos
./gradlew :app:bootRun --args='...' # arranca la app
```
