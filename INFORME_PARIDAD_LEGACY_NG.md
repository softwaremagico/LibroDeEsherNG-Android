# Informe de paridad LibroDeEsher legacy ⇄ NG / Android

Fecha: 2026-11-30. Alcance: comprobar primero la lógica de `LibroDeEsherNG` frente a
`LibroDeEsher` (legacy) e implementar lo que faltara; después comparar las ventanas AWT del legacy
con la app Android y documentar lo que falta.

## 1. Lógica revisada e implementada

Se encontraron tres huecos reales de lógica. Todos están corregidos y publicados en el commit
`51abb8a` de `softwaremagico/LibrodeesherNG` (`master`) y `d6435bb` de
`softwaremagico/LibroDeEsherNG-Android` (`main`):

1. **`Poder (Mínimo)` (`powerMinimum`) era un multiplicador equivocado.**
   - Legacy: `{Listas Básicas de Hechizos} (3r)[3]` se resolvía como `ChooseType.RANK`:
     `PerkLine.createSelectOptionsWindow()` expandía la categoría en sus listas de hechizos y
     `setPerkRankDecision()` guardaba `+1` rango por cada una de las **3 listas elegidas**
     (`getPreviousRanks(Skill)` suma uno por entrada de `skillsRanksChosen`).
   - NG: estaba migrado como `PER_RANK` sobre `listsBasicOfSpells`, es decir `+3 × rangos comprados`,
     sin crear los rangos.
   - Corrección: nuevo tipo `PerkBonusKind.EXTRA_RANKS` con `value=1` y `optionsToChoose=3`;
     `getPerkChoiceGrantOptions()` ofrece las listas de hechizos de la categoría, cada una recibe
     un rango real a través de `getPerkGrantedSkillRanks()` (incluido en
     `getSkillTotalRanks()`/`getSkillTotalRanksAtLevel()`). `PerkMigrationTool` emite ahora
     `EXTRA_RANKS` con valor 1 para los choose-N con marcador `r` sin `/`, y el importador legacy
     recupera `skillsRanksChosen` como decisión de la concesión.
2. **El generador aleatorio no gastaba los `languagePoints` de la raza.**
   - Legacy: `setRandomCultureAndRaceLanguages()` repartía
     `race.languagePoints + culture.languageRanksToChoose` en rangos de idioma.
   - NG: `Race#getLanguagePoints()` solo se usaba para calcular el coste de la raza; el generador
     rellenaba huecos opcionales pero no gastaba esos puntos.
   - Corrección: `spendRaceLanguagePoints()` reparte los puntos libres con la probabilidad legacy
     (`rangosActuales * specializationLevel + 15`), respetando el tope de cada idioma.
3. **Los rangos de afición aleatorios ignoraban el tope por categoría.**
   - Legacy: `getMaxRanksPerCulture(Category)` impedía acumular aficiones por encima del límite de
     rango por nivel de la categoría.
   - NG: solo se controlaba el presupuesto total de aficiones de la cultura.
   - Corrección: `orderedHobbySkills()` filtra las habilidades cuya categoría ya está llena, usando
     `getMaximumCategoryRanksThisLevel()`.

Verificación: focalizados en verde y batería NG completa en verde
(459 tests de `librodeesher-rules`, 93 de `librodeesher-random`, 92 de `librodeesher-pdf`,
`BUILD SUCCESS`). Logs: `opencode-logs/ng-full-after-logic.log` (idiomas/hobbies) y
`opencode-logs/ng-full-power-corrected.log` (semántica corregida de `Poder (Mínimo)`).
El diálogo Android de elección de perks se validó con el test focalizado
`AwtParityUiTest#perkOptionsAndWeaknessCanBeChosenFromTheUi` y con la batería instrumentada
UI-only de 73 tests (`OK (73 tests)`, 0 fallos, 0 errores).

4. **Hueco #4 (reparto libre de rangos de adiestramiento) implementado en Android.**
   - Legacy: `TrainingWindow`/`TrainingSkillLine` permitía elegir habilidad/lista y repartir los
     rangos libres (`ranksToDistribute`) de cada grant.
   - Android: `TrainingsFragment` no pasaba `additionalSkillRanksSelections` ni
     `additionalSpellListRanksSelections`, por lo que grants con rangos libres quedaban
     incompletos o fallaban.
   - Corrección: la UI de adiestramientos añade filas de reparto (opción + rangos) para los rangos
     libres de cada grant, recalcula opciones al cambiar la categoría elegida y pasa los mapas a
     `applyTrainingCategories()`. En reglas se añadió fallback de validación para grants de
     categorías de listas de hechizos sin `spellListGrant` anidados (p. ej. `Mago Principiante`),
     aceptando listas conocidas del catálogo. Commits: NG `09a6319`, Android `6a887aa`.

Verificación tras #4: NG `mvn test` → `BUILD SUCCESS` (rules/random/pdf). Android instrumentado
`connectedDebugAndroidTest` → `OK (73 tests)`, 0 fallos, 0 errores. Cobertura JaCoCo final:
**3878/4802 líneas (80,76 %)**, por encima del 80 % exigido (el total sube por el código nuevo).
Logs: `opencode-logs/android-final-power-fix-3.log`, `opencode-logs/android-gradle-full-power-fix.log`,
`/tmp/opencode/android-connected-trainings-fix2.log`.

5. **Huecos Android #1/#2/#3/#5/#6/#7 (pasada de cierre parcial/funcional).**
   - #1: presupuesto total de características editable en UI; NG permite configurar el total (`setCharacteristicsTemporalTotalPoints`, default 660).
   - #2: adolescencia de cultura usa grants resueltos y permite seleccionar opciones de categoría/habilidad/lista cuando existen; se aplica con `applyCultureAdolescenceRanks(...)`.
   - #3: afición `listOfSpells` gestionada en UI (lista permitida por raza/cultura + ± rangos con `isHobbySpellListAllowed`/`setHobbySpellListRank`). No hay panel separado de reparto de hechizos de adolescencia porque los datos actuales no exponen ese patrón.
   - #5: al aplicar adiestramiento se pueden seleccionar/aplicar objetos especiales (`applyTrainingSpecialItem`).
   - #6: objetos mágicos editables y bonos `CATEGORY`/`SKILL` seleccionables desde catálogo (IDs reales); `OTHERS` texto libre.
   - #7: huecos opcionales de idioma de trasfondo de raza asignables desde Historia (`assignOptionalBackgroundLanguage`).

Verificación tras esta pasada: NG `mvn test` → `BUILD SUCCESS`. Android `connectedDebugAndroidTest` → `OK (73 tests)`, 0 fallos, 0 errores. Cobertura JaCoCo alineada entonces: **3878/4802 líneas (80,76 %)**.

**Actualización posterior:** la última batería Android completa terminó con 76 tests, sin fallos
ni errores. El informe JaCoCo correspondiente registró **4107/5478 líneas (74,97 %)**: el
objetivo del 80 % vuelve a estar pendiente tras las modificaciones posteriores. La prueba UI
adicional de expansión exclusiva de categorías pasó de forma focalizada; todavía no está incluida
en esa batería completa ni en esa medición. Esta copia del informe se mantiene en el repositorio
Android; existe también una copia en la raíz del workspace.
Dos intentos posteriores de ejecutar la batería completa se interrumpieron por la desconexión
del emulador (el último terminó con un fallo gráfico del proceso del emulador); no produjeron
una medición de cobertura completa válida. La prueba UI focalizada de edición de idiomas pasó
tras compactar los controles y verificar incrementos, decrementos y navegación.

**Idiomas:** NG separa los rangos culturales importados de los añadidos mediante historial
para los personajes nuevos y las nuevas importaciones, sumando estos últimos una sola vez.
Las partidas NG antiguas no contienen información suficiente para separar con seguridad ambos
orígenes: conservan el cálculo anterior al cargarse y al guardarse de nuevo. Esta compatibilidad
mantiene también el posible doble cómputo en esos archivos; su migración sigue pendiente.
El importador recupera ahora el mapa de idiomas de historial de los ficheros legacy. En Gorju,
seis valores individuales se han contrastado con el PDF de referencia. «Hablar Habla Negra»
tiene 4 rangos anteriores en el PDF y 5 en NG al incluir el rango comprado en el nivel actual;
el PDF legacy representa este último por separado.
«Escribir Habla Común» también coincide tras corregir la resolución de dos IDs de catálogo
con el mismo nombre español, que antes separaba los rangos comprados de los iniciales.
«Hablar Habla Común» se ha corregido también: el PDF de Skaag confirma un rango anterior
y el fichero conserva otro del nivel actual. También se han unificado los IDs duplicados de
habla de los bosques y élfico alto al importar; las pruebas cubren la resolución de cada nombre
con datos sintéticos. Falta contrastar rangos comprados de esos cuatro casos con personajes
legacy reales que los contengan.
La unificación anterior se aplica a importaciones nuevas. Los archivos NG ya guardados pueden
conservar rangos en el ID alternativo, y ambos IDs siguen existiendo en el catálogo; todavía es
necesario revisar su migración y el posible cómputo duplicado al enumerar habilidades.

## 2. Ventanas legacy ⇄ Android: lo que falta

Se compararon las 186 clases GUI de `LibroDeEsher/librodeesher-gui` con los fragments, layouts y
menús de `LibroDeEsherNG-Android/app/src/main`. No se han reabierto los puntos ya cerrados en
`AUDITORIA_AWT_ANDROID.md` (menú superior con Guardar/Cargar/Eliminar, estilo Advisor, FAB
aleatorio, QR fuera de alcance, 65 categorías NG frente a 58 legacy, paridad byte a byte del PDF).

| # | Prioridad | Ventana/acción legacy | Estado en Android | Falta y consecuencia |
| --- | --- | --- | --- | --- |
| 1 | Alta | `CharacteristicsWindow` — presupuesto total editable de puntos de creación (`characteristic/CharacteristicsWindow.java:84-97,151-176`). | **Implementado (parcial).** `CharacteristicsFragment` permite tocar el total para ajustarlo; NG expone `get/setCharacteristicsTemporalTotalPoints()` (default 660). | Falta validación/UI de "muleta" exactamente como AWT y pruebas UI específicas del ajuste de presupuesto. La lógica base ya permite presupuestos distintos de 660. |
| 2 | Alta | `CultureWindow` → `ChooseCategoryPanel` / `CultureSkillLine` — elegir habilidades concretas y repartir rangos de adolescencia (`gui/culture/CultureSkillLine.java:105-124`). | **Implementado.** `CultureDetailsFragment` muestra selecciones y filas de reparto de rangos libres para los grants de adolescencia. | Falta ampliar pruebas UI que comprueben los repartos y su persistencia, no solo la apertura de la pantalla. |
| 3 | Alta | `CultureWindow` → `CompleteSpellPanel` / `SpellPanel` / `SpellLine` — repartir rangos de hechizos de cultura entre listas abiertas (`gui/culture/SpellLine.java:42-78`). | **Implementado.** Hay selección y reparto para listas de hechizos de adolescencia y para aficiones `listOfSpells`. | Falta comprobar mediante UI casos reales de cada tipo de grant y sus límites. |
| 4 | Alta | `TrainingWindow` → `CompleteCategoryPanel` / `TrainingSkillLine` — distribuir rangos libres de una categoría (`gui/training/TrainingSkillLine.java:100-141`). | **Implementado.** `TrainingsFragment` permite repartir rangos libres y pasa los mapas a `applyTrainingCategories()`. | Cerrado (ver sección 1, punto 4). |
| 5 | Media | `TrainingWindow.setTrainingObjects()` — obtener objetos especiales del adiestramiento (`gui/training/TrainingWindow.java:311-392,431-454`). | **Implementado.** El diálogo permite selección manual y tirada aleatoria, y muestra probabilidades. | Falta una prueba UI estricta que compruebe el resultado, sin omitir acciones fallidas. |
| 6 | Alta | `InsertMagicItemWindow` → `EditMagicItemPanel` / `ItemAdministratorPanel` — crear, editar y borrar objetos mágicos con selectores de categoría/habilidad/otro (`gui/item/magic/EditMagicItemPanel.java:180-372`). | **Implementado (parcial).** `EquipmentFragment` permite editar objetos (tocar fila) y seleccionar bonos de `CATEGORY`/`SKILL` desde catálogo de reglas (IDs reales); `OTHERS` sigue en texto libre. | No es un editor completo tipo AWT (no hay flujo idéntico de slots/edición avanzada); pero evita bonos inertes por nombres manuales en categoría/habilidad. |
| 7 | Alta | `BackgroundWindow` → `SelectBackgroundLanguagesWindow` / `BackgroundLanguageLine` — asignar idiomas opcionales de trasfondo y sus rangos (`gui/background/SelectBackgroundLanguagesWindow.java:102-126,168-201`; `BackgroundLanguageLine.java:64-145`). | **Implementado.** `HistoryFragment` muestra huecos opcionales y controles independientes de habla y escritura con límites. | Falta validar exhaustivamente mediante UI la edición y la persistencia; las partidas NG antiguas con rangos mezclados conservan el cálculo anterior. |

### Pantallas Android sin equivalente legacy (contexto, no huecos)

- Asistente guiado de creación (`ui/assistant/CharacterAssistantFragment.java`).
- Preferencias persistentes de generación aleatoria.
- Navegador de wiki/reglas (`ui/wiki/WikiFragment.java`).
- Pantallas de catálogos de desarrollo y categorías de armas (`ui/categories`, `ui/weapontiers`).

Estas son comodidades añadidas por la app; no representan funcionalidad legacy perdida.

## 3. Recomendación de orden

1. Reforzar las pruebas UI de repartos de adolescencia, idiomas y objetos especiales, con
   aserciones de resultados y persistencia.
2. Revisar la migración de partidas NG anteriores con rangos culturales y de historial mezclados.
3. Completar la validación del presupuesto y revisar la edición avanzada de objetos mágicos.
4. Repetir la batería completa y medir cobertura sin omitir código para alcanzar el 80 %.

## 4. Fuera de alcance o aceptado

- QR de Advisor: no existe en AWT y se decidió no incorporarlo.
- Paridad byte a byte del PDF en la fila donde NG tiene 65 categorías frente a 58 del legacy: diferencia aceptada.
- Tests instrumentados UI-only: se mantiene la restricción de no llamar APIs internas de la librería;
  ninguno de los cambios de esta revisión la rompe.
