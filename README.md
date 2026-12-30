# Hitos: waypoints para Minecraft 1.21.1 (Fabric)

## Hitos 1.1.0

Actualiza el servidor y todos los clientes juntos. Se conservan los JSON personales.
Las marcas nuevas son privadas por defecto. Las muertes y tumbas siempre son personales.
Con B, los operadores de nivel 2 o superior pueden pulsar Privado para cambiar a Público antes de guardar.
Los públicos se guardan en hitos/public.json del mundo. En M solo los operadores pueden editarlos,
eliminarlos u ocultarlos para todos. Los demás jugadores los ven en modo de solo lectura.
El HUD solo muestra las marcas visibles de la dimensión actual.

Para probar con dos cuentas, crea un privado y un público como operador. Comprueba que la otra
cuenta solo vea el público, incluso tras reconectar. Edita y borra el público y revisa ambas listas.
Comprueba también que las muertes de cada cuenta solo aparezcan en su propia lista.

## Compilar

Con Java 21 instalado y conexión a internet, dentro de esta carpeta:

    gradlew.bat build        (Windows)
    ./gradlew build          (Linux / macOS)

El mod queda en `build/libs/hitos-1.2.0+1.21.1.jar` (no uses el `-sources`).

Sin instalar nada: sube la carpeta a un repositorio de GitHub. En la pestaña *Actions*
se compila solo y el `.jar` se descarga como artefacto `hitos`.

### Si sale "Mod was built with a newer version of Loom"

Es un caché viejo de Loom, no un error del código. Cierra Gradle y borra estas carpetas:

* `.gradle` y `build` dentro de la carpeta del mod.
* `%USERPROFILE%\.gradle\caches\fabric-loom` (Windows) o `~/.gradle/caches/fabric-loom` (Linux/macOS).

Después ejecuta `gradlew.bat build` otra vez (con el `gradlew` de esta carpeta, que descarga el Gradle correcto).
No cambies la versión de Loom en `build.gradle`.

## Instalar

En `mods/`: este `.jar` y Fabric API. Para las tumbas, además Gravestones y PneumonoCore.
En multijugador va en el servidor y en cada cliente.

## Uso

* `B`: nuevo waypoint en tu posición. `M`: lista. Ambas se cambian en Controles.
* Al apuntar a un icono aparecen nombre y distancia.
* Con Gravestones, cada muerte con tumba (la posición la da la API de Gravestones; si no responde, se busca en 6 bloques a la redonda) crea una marca que dura mientras la tumba exista
  (o hasta que la borres). Sin tumba se crea una marca de muerte que solo borras tú.
* Calavera blanca: enlazada a una tumba. Calavera roja: muerte sin tumba.
* El botón `TP` de la lista requiere trucos activados o ser operador.
* Las marcas de muerte usan una calavera; puedes cambiarles icono, color y nombre, no la posición.
* Si una tumba desaparece en un chunk sin cargar, la marca se quita cuando el chunk vuelva a cargarse.

## Qué probar

1. Morir con Gravestones: la calavera sale blanca y por encima de la tumba.
2. Recoger la tumba: la marca desaparece en 1 segundo.
3. Morir en el Nether y volver: la marca sigue allí.
4. Salir del mundo y entrar: los waypoints siguen.
5. Comprobar que el icono queda sobre el bloque al girar la cámara y con el balanceo activado.
