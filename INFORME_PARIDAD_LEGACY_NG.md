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

**Idiomas:** NG separa los rangos culturales importados de los añadidos mediante historial
para los personajes nuevos y las nuevas importaciones, sumando estos últimos una sola vez.
Las partidas NG antiguas no contienen información suficiente para separar con seguridad ambos
orígenes: conservan el cálculo anterior al cargarse y al guardarse de nuevo. Esta compatibilidad
mantiene también el posible doble cómputo en esos archivos; su migración sigue pendiente.
El importador recupera ahora el mapa de idiomas de historial de los ficheros legacy. En Gorju,
seis valores individuales se han contrastado con el PDF de referencia. «Hablar Habla Negra»
tiene 4 rangos anteriores en el PDF y 5 en NG al incluir el rango comprado en el nivel actual;
el PDF legacy representa este último por separado.

## 2. Ventanas legacy ⇄ Android: lo que falta

Se compararon las 186 clases GUI de `LibroDeEsher/librodeesher-gui` con los fragments, layouts y
menús de `LibroDeEsherNG-Android/app/src/main`. No se han reabierto los puntos ya cerrados en
`AUDITORIA_AWT_ANDROID.md` (menú superior con Guardar/Cargar/Eliminar, estilo Advisor, FAB
aleatorio, QR fuera de alcance, 65 categorías NG frente a 58 legacy, paridad byte a byte del PDF).

| # | Prioridad | Ventana/acción legacy | Estado en Android | Falta y consecuencia |
| --- | --- | --- | --- | --- |
| 1 | Alta | `CharacteristicsWindow` — presupuesto total editable de puntos de creación (`characteristic/CharacteristicsWindow.java:84-97,151-176`). | **Implementado (parcial).** `CharacteristicsFragment` permite tocar el total para ajustarlo; NG expone `get/setCharacteristicsTemporalTotalPoints()` (default 660). | Falta validación/UI de "muleta" exactamente como AWT y pruebas UI específicas del ajuste de presupuesto. La lógica base ya permite presupuestos distintos de 660. |
| 2 | Alta | `CultureWindow` → `ChooseCategoryPanel` / `CultureSkillLine` — elegir habilidades concretas y repartir rangos de adolescencia (`gui/culture/CultureSkillLine.java:105-124`). | **Implementado (parcial).** `CultureDetailsFragment` usa `getResolvedAdolescenceRanks()` y muestra selectores para opciones de categoría y para elecciones de habilidad/lista cuando el grant las ofrece; aplica con `applyCultureAdolescenceRanks(...)`. | No hay reparto manual de rangos libres de adolescencia (`ranksToDistribute` sobrantes) porque los datos actuales no exponen ese caso; si apareciera, haría falta UI de distribución análoga a adiestramientos. |
| 3 | Alta | `CultureWindow` → `CompleteSpellPanel` / `SpellPanel` / `SpellLine` — repartir rangos de hechizos de cultura entre listas abiertas (`gui/culture/SpellLine.java:42-78`). | **Implementado (parcial).** El marcador `listOfSpells` de aficiones se gestiona en UI: selector de lista permitida (`isHobbySpellListAllowed`) y ± rangos (`setHobbySpellListRank/getHobbySpellListRank`). | No existe panel completo de "hechizos de cultura" separado para grants de adolescencia con reparto libre entre listas abiertas (los datos actuales no traen ese patrón). Falta ese panel si aparece un caso real. |
| 4 | Alta | `TrainingWindow` → `CompleteCategoryPanel` / `TrainingSkillLine` — distribuir rangos libres de una categoría (`gui/training/TrainingSkillLine.java:100-141`). | **Implementado.** `TrainingsFragment` permite repartir rangos libres y pasa los mapas a `applyTrainingCategories()`. | Cerrado (ver sección 1, punto 4). |
| 5 | Media | `TrainingWindow.setTrainingObjects()` — obtener objetos especiales del adiestramiento (`gui/training/TrainingWindow.java:311-392,431-454`). | **Implementado (básico).** Al aplicar un adiestramiento, si hay `specialItems` se muestra un diálogo y se aplica el seleccionado con `applyTrainingSpecialItem()`. | No reproduce el flujo completo legacy de probabilidad/tiradas automáticas por UI; permite seleccionar/aplicar el objeto especial desde la UI. |
| 6 | Alta | `InsertMagicItemWindow` → `EditMagicItemPanel` / `ItemAdministratorPanel` — crear, editar y borrar objetos mágicos con selectores de categoría/habilidad/otro (`gui/item/magic/EditMagicItemPanel.java:180-372`). | **Implementado (parcial).** `EquipmentFragment` permite editar objetos (tocar fila) y seleccionar bonos de `CATEGORY`/`SKILL` desde catálogo de reglas (IDs reales); `OTHERS` sigue en texto libre. | No es un editor completo tipo AWT (no hay flujo idéntico de slots/edición avanzada); pero evita bonos inertes por nombres manuales en categoría/habilidad. |
| 7 | Alta | `BackgroundWindow` → `SelectBackgroundLanguagesWindow` / `BackgroundLanguageLine` — asignar idiomas opcionales de trasfondo y sus rangos (`gui/background/SelectBackgroundLanguagesWindow.java:102-126,168-201`; `BackgroundLanguageLine.java:64-145`). | **Implementado (parcial).** `HistoryFragment` muestra huecos opcionales de trasfondo de la raza y asigna idioma con `assignOptionalBackgroundLanguage()`. | No hay spinner de distribución habla/escritura por hueco con tope visual idéntico al legacy; la asignación del hueco y su efecto en el modelo sí quedan cubiertos. |

### Pantallas Android sin equivalente legacy (contexto, no huecos)

- Asistente guiado de creación (`ui/assistant/CharacterAssistantFragment.java`).
- Preferencias persistentes de generación aleatoria.
- Navegador de wiki/reglas (`ui/wiki/WikiFragment.java`).
- Pantallas de catálogos de desarrollo y categorías de armas (`ui/categories`, `ui/weapontiers`).

Estas son comodidades añadidas por la app; no representan funcionalidad legacy perdida.

## 3. Recomendación de orden

1. **#2 y #4** son los huecos con mayor impacto jugable: el usuario no puede expresar decisiones que
   las reglas ya soportan y algunos adiestramientos quedan incompletos. La API NG está lista; solo falta
   la UI de selección múltiple con reparto de rangos.
2. **#6** evita que los bonos introducidos en Android sean inertes; conviene hacerlo antes de ampliar
   cualquier otro editor de equipo.
3. **#3 y #7** comparten patrón (spinners por opción + validación de tope) y pueden implementarse con
   un componente común.
4. **#1** requiere añadir un setter de presupuesto en NG y persistirlo, además del campo en la UI.
5. **#5** es de menor prioridad: la lógica NG ya existe y el efecto es cosmético/objetos extra.

## 4. Fuera de alcance o aceptado

- QR de Advisor: no existe en AWT y se decidió no incorporarlo.
- Paridad byte a byte del PDF en la fila donde NG tiene 65 categorías frente a 58 del legacy: diferencia aceptada.
- Tests instrumentados UI-only: se mantiene la restricción de no llamar APIs internas de la librería;
  ninguno de los cambios de esta revisión la rompe.
