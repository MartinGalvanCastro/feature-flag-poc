# Propuesta de Ingeniería — Adopción de Feature Flags

*Elaborado por Martín David Galván Castro*

*Repositorio del POC: <https://github.com/MartinGalvanCastro/feature-flag-poc>*

## 1. Resumen

Hoy en la organización cambiar el comportamiento de un servicio en tiempo de ejecución pasa por **modificar un archivo de properties y reiniciar el servicio**. Esto convierte cualquier ajuste — desde activar una nueva feature, hasta apagarla de emergencia cuando se rompe — en un evento de despliegue. No es una limitación menor: es el techo de nuestra capacidad de operar producción con rapidez y de trabajar sobre código de alta complejidad sin asumir riesgo de regresión cada vez que tocamos algo.

Esta propuesta plantea **adoptar una plataforma real de feature flags**, definir un **estándar de uso a nivel de código** para que cualquier equipo en la organización lo aplique de forma consistente, y recomienda **Unleash OSS** como punto de partida. Las dos cosas son separables: el estándar de patrones aplica con cualquier proveedor; la elección de proveedor es la decisión de infra. Lo más importante de este documento es la primera parte.

## 2. Por qué feature flags, y por qué ahora

### El estado actual

Cuando hoy queremos cambiar el comportamiento de un servicio sin tocar código nuevo — apagar una feature problemática, habilitar algo solo para un cliente, hacer un rollout incremental — el único mecanismo disponible es:

1. Editar un atributo en un archivo `application.properties` (o equivalente).
2. Crear un PR, esperar revisión.
3. Mergear y disparar pipeline de despliegue.
4. Esperar a que el servicio se reinicie en todos los environments afectados.

Esto significa que **la unidad mínima de cambio operacional es un despliegue completo**. Tres consecuencias concretas:

- **Cualquier rollback es un release.** Cuando algo se rompe en producción, "apagar la feature nueva" no es una operación de segundos; es un nuevo PR + pipeline + reinicio. El MTTR está acotado por el tiempo de despliegue, no por la velocidad de quien detectó el problema.
- **No hay forma segura de probar código nuevo en producción.** La única manera de validar comportamiento real es desplegarlo activado para todos. No existe la opción de habilitarlo para 1% de usuarios.
- **El código complejo bajo refactor se vuelve aún más arriesgado.** En servicios donde el blast radius de un cambio es difícil de calcular — exactamente nuestra situación con el trabajo de migración actual — desplegar cambios sin red de seguridad amplifica el riesgo de cada PR. La alternativa hoy es desplegar y rezar, o no desplegar.

### Qué resuelve un sistema de feature flags

Un sistema de feature flags introduce una capa de configuración **dinámica**, externa al ciclo de vida del despliegue. Cada flag es una variable consultable en tiempo de ejecución, controlable desde una UI, y el efecto del cambio se observa en segundos.

Esto desbloquea tres categorías de cambio que hoy nos cuesta hacer:

1. **Operación**: apagar funcionalidad sin redeploy (kill switch), rotar comportamiento por tenant/región/plan, habilitar features de emergencia.
2. **Releases seguros**: rollouts incrementales por porcentaje, dark launches donde el código nuevo coexiste con el viejo y el switcheo es un toggle, validación gradual antes de exponer a todos.
3. **Experimentación ligera**: bucketing consistente para A/B sencillo, sin necesidad de un motor estadístico propio.

Los tres se aplican directamente a problemas que tenemos hoy en el servicio bajo refactor.

### Por qué no basta con "mejoremos el sistema de properties"

Una respuesta tentadora sería "agreguemos una UI sobre nuestros properties actuales y hagamos hot-reload del archivo". El problema es que duplica trabajo que ya está resuelto: una plataforma de feature flags ya trae UI, audit log, control de acceso, polling consistente, bucketing por usuario, segmentación por atributos, y SDKs maduros para cada lenguaje. Construirlo nosotros es una inversión que reemplaza una herramienta gratuita, no que llena un hueco.

## 3. Estándar de uso a nivel de código

Esta es la sección más importante del documento. Define **cómo** se consume un flag desde código Java de forma consistente en toda la organización.

La POC valida tres patrones distintos. **No es uno u otro** — los tres conviven en el mismo codebase y cada uno tiene un caso de uso donde gana claramente. La regla de la organización debe ser: usar **el patrón apropiado para el escenario**, no defaultear al mismo siempre.

### 3.1 El puerto común

Independientemente del patrón elegido, todo código consume flags a través de un **puerto único** y un **registro tipado** de los flags existentes:

```java
public interface FeatureFlags {
    boolean isEnabled(String key, EvalContext ctx);
    String  variant(String key, String defaultValue, EvalContext ctx);
    default boolean isEnabled(String key) { return isEnabled(key, EvalContext.anonymous()); }
}

public enum AppFlag {
    FRIENDLY_GREETING("friendly-greeting-enabled"),
    NEW_CHECKOUT("new-checkout-enabled"),
    RISKY_FEATURE("risky-feature-enabled"),
    EXPERIMENT_VARIANT("experiment-variant");

    private final String key;
    AppFlag(String k) { this.key = k; }
    public String key() { return key; }
    public boolean isActive() { return Flags.isEnabled(key); }
}
```

El enum es la única fuente de verdad de las claves de flags en código — evita typos, da autocompletado, y permite a un check de CI validar que las claves del código existen en el proveedor. Esto aplica con cualquier proveedor.

### 3.2 Patrón 1 — Enum estático (Togglz-style)

El sitio de consumo invoca el flag como una propiedad del enum. **Cero inyección de dependencias** para la consulta. Detrás, un accesor estático resuelve el `FeatureFlags` real que Spring inicializa al arrancar.

**Cómo se ve en el código:**

```java
@Service
public class GreetingService {
    public String greet(String user) {
        return AppFlag.FRIENDLY_GREETING.isActive()
                ? "Hey " + user + "!"
                : "Hello " + user;
    }
}
```

El servicio no inyecta nada relacionado con flags. El contexto del usuario (atributos como `plan`, `country`) viaja implícitamente a través de un bean request-scoped que el accesor estático consulta.

**Casos de uso donde gana (siempre desde el lente de un servicio backend):**

- Toggle de verbosidad o sampling de logs por endpoint, servicio o ruta concreta.
- Toggle de instrumentación temporal: enviar métricas adicionales mientras se investiga un incidente, sin redeploy para apagarlas después.
- Toggle de campos no críticos en payloads de respuesta: metadata extra de debug, headers de diagnóstico, info de versión que no rompe contrato.
- Toggle de comportamiento por defecto de tooling interno: cadencia de un job batch, tamaño de batch, habilitar/deshabilitar un job programado.
- Toggle de tracing distribuido: activar spans extra en un endpoint problemático sin tocar el código.

**Casos de uso donde pierde:**

- **Cualquier lógica que se vaya a unit-testear con flags variando.** El accesor estático complica enormemente los mocks. Si necesitas verificar comportamiento con `flag=true` y con `flag=false`, este patrón te obliga a manipular estado global entre tests, lo cual es frágil.
- **Kill switches y código crítico.** El "hidden dependency" — el hecho de que el constructor del servicio no declara que consulta flags — esconde el comportamiento y dificulta entender el blast radius desde el código.
- **Cualquier código donde quieras explicitar que el comportamiento depende de configuración externa.**

**Trade-off principal**: ergonomía máxima al costo de testabilidad mínima.

### 3.3 Patrón 2 — Strategy + router

El servicio **depende de una interfaz**, no del flag. Una clase router separada es la única que conoce el flag y elige la implementación. El consumidor del servicio nunca aprende que existen flags.

**Cómo se ve en el código:**

```java
// La interfaz del dominio. Ningún consumer la conoce más allá de esto.
public interface Checkout {
    String process(String user);
}

// Dos implementaciones reales del comportamiento.
@Component("legacyCheckout")
class LegacyCheckout implements Checkout {
    public String process(String user) { return "legacy checkout for " + user; }
}

@Component("newCheckout")
class NewCheckout implements Checkout {
    public String process(String user) { return "new checkout v2 for " + user; }
}

// El ÚNICO sitio del codebase que conoce el flag. Implementa la misma interfaz.
@Primary
@Component
public class CheckoutRouter implements Checkout {
    private final Checkout legacy;
    private final Checkout newCheckout;

    public CheckoutRouter(
            @Qualifier("legacyCheckout") Checkout legacy,
            @Qualifier("newCheckout") Checkout newCheckout) {
        this.legacy = legacy;
        this.newCheckout = newCheckout;
    }

    @Override
    public String process(String user) {
        Checkout target = AppFlag.NEW_CHECKOUT.isActive() ? newCheckout : legacy;
        return target.process(user);
    }
}

// El servicio consumidor depende de Checkout, no de FeatureFlags. Limpio.
@Service
@RequiredArgsConstructor
public class CheckoutService {
    private final Checkout checkout;  // Spring inyecta el @Primary, o sea el router
    public String process(String user) { return checkout.process(user); }
}
```

**Casos de uso donde gana:**

- **Dark launches de comportamiento significativo**: un nuevo procesador de pagos coexistiendo con el viejo, un motor de pricing v2 al lado del v1, un nuevo cliente HTTP/SDK reemplazando una integración legacy.
- **Migraciones de implementación** donde quieres mantener ambas vías activas hasta validar la nueva con confianza.
- **Refactors grandes donde la nueva implementación es no trivial** y querés poder switchearla por usuario / tenant / porcentaje.
- Escenarios donde la limpieza del retiro del flag importa: cuando llegue el momento de borrar el flag, eliminás el router y la implementación vieja en un solo PR, sin que el resto del código se entere.

**Casos de uso donde pierde:**

- **Cambios triviales de 1-2 líneas.** Crear una interfaz + dos implementaciones + un router para un cambio cosmético es ceremonia injustificada.
- **Flags que combinan varias decisiones**: si un mismo flag controla cinco branches distintos dispersos en código, el patrón no aplica directamente — necesitarías cinco interfaces.
- **Kill switches simples** donde no hay una "implementación alternativa", solo un "no hacer la cosa nueva".

**Trade-off principal**: el código consumidor queda totalmente limpio (no conoce flags) al costo de más tipos y boilerplate. Vale la pena cuando el comportamiento gateado es de tamaño no trivial.

### 3.4 Patrón 3 — Inyección clásica (default)

El servicio **inyecta `FeatureFlags`** por constructor y consulta el flag explícitamente. Construye el `EvalContext` cuando necesita pasar atributos del usuario para targeting.

**Cómo se ve en el código:**

```java
@Service
@RequiredArgsConstructor
public class RiskyFeatureService {
    private final FeatureFlags flags;
    private final UserRepository users;

    public String execute(String userId) {
        User user = users.findById(userId).orElseThrow();
        if (flags.isEnabled(AppFlag.RISKY_FEATURE.key(), EvalContext.fromUser(user))) {
            throw new RiskyFeatureBrokenException();   // kill switch dispara
        }
        return "safe fallback response for " + userId;
    }
}
```

**Casos de uso donde gana — y este es el default que debe usarse cuando no hay razón clara para los otros dos:**

- **Kill switches operacionales** — el caso canónico de feature flags. El servicio explícitamente verifica si debe ejecutar la nueva ruta. Si algo falla, alguien apaga el flag desde la UI y la app cae instantáneamente al path seguro.
- **Targeting por atributos del usuario**: "habilitar para `plan=enterprise`", "habilitar solo para usuarios de Argentina", "habilitar para el 5% de la base".
- **Rollouts incrementales por porcentaje** — el SDK del proveedor hace el bucketing consistente; tu servicio solo consulta.
- **Entitlements operacionales temporales** (no entitlements de modelo de dominio, que pertenecen al sistema de auth).
- **Cualquier código que se vaya a testear con varios estados de flag**: con DI mockeas trivialmente.
- **Experimentos A/B simples** — el servicio inyecta `FeatureFlags` y consulta `variant(...)`.

**Casos de uso donde pierde:**

- Cuando el cambio es totalmente cosmético y no necesitás testear contra el flag (usá Patrón 1).
- Cuando la decisión es "cuál de dos implementaciones grandes corre" (usá Patrón 2).

**Trade-off principal**: máxima testabilidad y explicitud, al costo de una inyección adicional. La explicitud es una virtud aquí: el constructor declara que el servicio depende de configuración externa.

### 3.5 Matriz: qué patrón para qué caso de uso

| Caso de uso | Patrón recomendado | Razón |
|---|---|---|
| Kill switch (apagar feature rota en producción) | 3 | Debe ser explícito y testeable; el sitio de consulta es crítico |
| Rollout gradual por porcentaje | 3 | El SDK hace el bucketing; el servicio inyecta y consulta |
| Targeting por atributos (plan, región, tenant) | 3 | Necesitás pasar el `EvalContext` con el usuario |
| Dark launch con implementación alternativa real | 2 | El router aísla el flag; el servicio no lo conoce |
| Migración de cliente/SDK/integración legacy → nuevo | 2 | Dos implementaciones de la misma interfaz; switcheable |
| Toggle de verbosidad / sampling de logs por endpoint | 1 | Operacional, no en hot path de negocio |
| Toggle de instrumentación temporal (métricas extra, spans de tracing) | 1 | Operacional, sin lógica de negocio que testear |
| Habilitar/deshabilitar un job batch o cambiarle su cadencia | 1 | Operacional, no requiere testear con el flag variando |
| Toggle de campos no críticos en payloads de response (metadata de debug, etc.) | 1 | Cambio inocuo del contrato, no testeado contra el flag |
| Entitlement de plan (función premium / free) | 3 | Necesitás contexto del usuario, debes testearlo |
| Experimentación A/B simple (control vs treatment) | 3 | Consulta `variant(...)` con el `EvalContext` |
| Refactor de un módulo entero con nueva implementación | 2 | El uso clásico del strategy + router |

### 3.6 Convenciones operativas que aplican a los tres patrones

- **Naming**: kebab-case, descriptivo. Patrón sugerido `<area>-<feature>-enabled` para booleanos, `<area>-<feature>-variant` para variantes. Ejemplos: `checkout-v2-enabled`, `pricing-rollout-percentage`, `onboarding-flow-variant`.
- **Registro tipado obligatorio**: el enum `AppFlag` (o equivalente por servicio) es la única fuente de verdad. Cualquier consulta a un flag pasa por una constante del enum, nunca por un literal de string.
- **Default seguro**: cada flag debe documentar qué pasa cuando el proveedor está caído o el flag no existe todavía. Para kill switches el default es `false` (la nueva ruta no se ejecuta, la app cae al path estable). Para releases el default también es `false`. La regla: **el default debe dejar el servicio en su estado más conservador**.
- **Comportamiento ante caída del proveedor**: la app **debe arrancar y operar** con defaults seguros si el proveedor está caído al boot. Esto se logra usando polling asíncrono del SDK (validado en la POC). No usar `synchronousFetchOnInitialisation` o equivalentes que bloqueen el arranque.
- **Ciclo de vida**: cada flag se crea con una fecha de revisión en la descripción del flag dentro del proveedor. Revisión periódica (mensual o trimestral según volumen) para eliminar flags muertos. Un flag estable en el mismo estado durante mucho tiempo es candidato a borrarse y hardcodear la decisión.

## 4. Plataformas evaluadas

Se evaluaron **dos alternativas OSS auto-hospedadas**: Unleash y Flagsmith. Ambas funcionan; ambas cubren los requisitos. La elección entre las dos es secundaria comparada con el estándar de la sección 3.

### 4.1 Unleash

Plataforma OSS escrita en Node, respaldada por Bakken & Bæck. SDK Java de los más maduros del mercado entre opciones OSS y de pago. Las credenciales de admin vienen baked en la imagen (`admin` / `unleash4all`) y el SDK token se pre-aprovisiona vía env var del compose, lo que reduce el setup inicial a un `docker compose up`.

![Unleash — lista de features con tipos semánticos](images/unleash-03-features-list.png)

Cada flag tiene **estrategias** por environment. La estrategia default (`flexibleRollout`) cubre los casos comunes: porcentaje de rollout, stickiness, y constraints sobre el evaluation context. Las constraints se aplican inline a la estrategia y consultan los atributos del request — en nuestra POC, `plan` y `country`.

![Unleash — flag con strategy expandida y constraints](images/unleash-06-experiment-strategy.png)

**Diferencias OSS vs Pro/Enterprise** (lo que el OSS no tiene):

- SSO (SAML, OIDC)
- RBAC granular con roles custom
- Proyectos múltiples con aislamiento (el OSS sólo soporta un proyecto efectivo)
- Change requests con aprobaciones
- Audit log avanzado y retención extendida
- Edge accelerator (cache distribuida de baja latencia)
- Compliance certificada (SOC 2) y soporte oficial con SLA

### 4.2 Flagsmith

Plataforma OSS escrita en Django + React, respaldada por Bullet Train Ltd. Foco en segmentación rica por traits de usuario y en remote config (no solo booleanos). Requiere registro manual del primer admin en la UI; no trae credenciales por defecto ni env var para pre-aprovisionarlas.

![Flagsmith — lista de features con summary cards](images/flagsmith-03-features-list.png)

Flagsmith modela las variantes como un tipo separado de feature ("Multivariate"), con un valor de control y variantes adicionales con pesos. La segmentación se gestiona a nivel de proyecto como reglas reutilizables, y se aplican a features mediante segment overrides.

![Flagsmith — feature multivariate con control + variantes](images/flagsmith-05-multivariate-detail.png)

**Diferencias OSS vs Enterprise** (lo que el OSS no tiene):

- SSO (SAML, OIDC, LDAP)
- RBAC granular con roles custom
- Change requests con aprobaciones
- Real-time updates vía Server-Sent Events (el OSS usa polling)
- Multi-region deployments
- Compliance certificada (SOC 2, HIPAA, ISO 27001) y soporte oficial

### 4.3 Otras alternativas, mencionadas no evaluadas

- **Statsig**: feature flags + experimentación con motor estadístico nativo. SDK Java maduro + OpenFeature provider oficial. Self-hosting limitado al data plane; control plane es SaaS. Free tier generoso, pago por evaluaciones/MAU.
- **AWS AppConfig**: configuración dinámica de AWS. Cubre flags simples; carece de variants ricos y UI orientada a no técnicos. SDK vía AWS SDK + OpenFeature community provider. Pay-per-use, muy bajo costo.
- **Datadog Feature Flags**: integrado al stack de observabilidad de Datadog. SDK Java + OpenFeature provider oficial. Pricing como addon del plan Datadog existente. **Ya hay una prueba corriendo con Datadog Feature Flags en otro equipo de la organización** — vale la pena recoger ese feedback antes de descartarlos como opción.

## 5. Recomendación

**Proveedor recomendado para iniciar el roll-out interno**: **Unleash OSS**.

Razones:

- **SDK Java más maduro** entre las opciones evaluadas. Cadencia de releases frecuente, soporte robusto de variantes y constraints, mapeo natural al `EvalContext` que adoptamos en el estándar.
- **Menor fricción de setup**: el SDK token pre-aprovisionable y las credenciales de admin baked permiten que un developer levante el stack y consulte flags sin pasos manuales fuera del compose.
- **Tipos semánticos de flag** (release, kill-switch, experiment, etc.) que aunque son metadata, ayudan a comunicar intent al equipo y filtrar dashboards cuando la cantidad de flags crece.
- **Constraints inline + segments reutilizables**: cubre el caso de targeting puntual y la regla compartida sin obligar a entender la diferencia desde el primer día.

Flagsmith no es una mala elección — gana en UX orientada a operadores no técnicos y en la separación explícita de client-side/server-side keys. Pero en nuestro contexto (equipo de ingeniería como primer consumidor, foco en consistencia del SDK Java, deseo de menor ceremonia operativa), Unleash es mejor encaje.

**Recomendación de patrones**: los tres descritos en la sección 3 son los patrones permitidos a nivel de organización. La matriz de la sección 3.5 es la guía de cuándo usar cada uno.

## 6. Decisión solicitada

1. **Adoptar el estándar de uso de la sección 3** como guía para los equipos de la organización al integrar feature flags.
2. **Adoptar Unleash OSS** como proveedor inicial para implementar el estándar.
3. **Designar owners**:
   - Owner del **estándar** (sección 3): quién mantiene la guía y resuelve dudas de patrones / naming / lifecycle.
   - Owner de la **infraestructura del proveedor**: quién opera Unleash y su backing store.
4. **Confirmar stakeholders** que deben revisar y firmar este documento.

El plan de implementación, cronograma, decisiones de despliegue (entorno, multi-AZ, backups, integración con CI/CD) quedan fuera del scope de este documento y se definen una vez aprobada la propuesta.

## Apéndice — Código de referencia

Repositorio de la POC: <https://github.com/MartinGalvanCastro/feature-flag-poc>.

Archivos clave de cada patrón:

- Patrón 1 (enum estático): `src/main/java/com/khz/featureflagpoc/service/GreetingService.java` + `flags/Flags.java` + `flags/AppFlag.java`
- Patrón 2 (strategy + router): `src/main/java/com/khz/featureflagpoc/service/CheckoutRouter.java` + `service/CheckoutService.java` + `service/checkout/*`
- Patrón 3 (inyección clásica): `src/main/java/com/khz/featureflagpoc/service/RiskyFeatureService.java` + `service/ExperimentService.java`
- Puerto compartido: `src/main/java/com/khz/featureflagpoc/flags/FeatureFlags.java` + `flags/EvalContext.java`
- Adapters por proveedor: `src/main/java/com/khz/featureflagpoc/flags/unleash/UnleashAdapter.java` + `flags/flagsmith/FlagsmithAdapter.java`

Documentación de usuario de la POC: `README.md` en la raíz del repositorio.
