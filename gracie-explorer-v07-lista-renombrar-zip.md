# Lista gracie-explorer (v07)

## Pedidos
### P1 (chat 1, título "explorer") — ABIERTO
*Pedido:*
1. Cuando comprime algo a un zip no se muestra realmente un progreso; en general muchas ventanas no muestran ningún progreso.
2. Pregunta si hay forma de que lo que se borra dentro de un zip, o si es muy largo, se borre más rápido.
3. Pregunta si se puede hacer que lo borrado vaya a la papelera que tiene su sistema, no una nueva creada dentro de la app; con todo: carpetas, archivos, etc.

*Resultado final:*
1. Comprimir, copiar, mover, extraer y borrar muestran una barra que avanza de verdad.
2. Borrar dentro de un zip grande tarda claramente menos.
3. Carpetas y archivos borrados aparecen en la papelera del sistema (no en una propia de la app).

*Estado:* 1 y 2 hechos (falta que ella los pruebe) · 3 parcial (v04): fotos y videos van a la papelera de Android/Galería; zips, demás archivos y carpetas a la papelera de la app, porque en la de Android quedan ocultos.
*Su respuesta (chat 2):* en la prueba todo quedó como archivo oculto "trashed"; las imágenes sí salen en la papelera, los zips no salen ni en la de Samsung ni en la de la app, "sirve de poco".

### P2 (chat 2) — ABIERTO
*Pedido:* que siga (con lo siguiente de la lista) y a la vez que la app pida el permiso "manage media" al iniciar la app, o cuando se quiera borrar con papelera por primera vez y no lo tenga.
*Resultado final:* sin el permiso, la app lo pide al abrir y al borrar fotos/videos a la papelera; con el permiso no vuelve a salir.
*Estado:* hecho en v05 (falta que ella lo pruebe).

## Proyecto
Explorador de archivos Android (Kotlin, Compose), paquete com.raival.compose.file.explorer. zip4j 2.11.5. Compila ella vía GitHub.
En app/src/main/java/com/raival/compose/file/explorer/screen/main/tab/files/: task/ (CompressTask, CopyTask, DeleteTask, RenameTask, ApksMergeTask, TaskManager), ui/dialog/TaskRunningDialog.kt (ventana de progreso, ahora puesta en screen/main/MainActivity.kt), ui/dialog/DeleteConfirmationDialog.kt.

## Hecho
- v01 (gracie-explorer-v01-fix-progreso-tareas.zip): P1.1. task/TaskProgress.kt (nuevo); progreso por tamaño en comprimir, copiar/mover/extraer/añadir a zip; borrar cuenta cada archivo; unir APKS muestra barra en movimiento; la ventana de progreso se ve en cualquier pestaña.
- v02 (gracie-explorer-v02-fix-borrar-zip.zip): incluye v01 + P1.2. task/ZipRemove.kt (nuevo): al borrar dentro de un zip copia lo que queda sin recomprimir; DeleteTask lo usa. "Detener" funciona a mitad.
- v04 (gracie-explorer-v04-fix-papelera-zips.zip): SystemTrash solo manda fotos y videos indexados como tales; el resto va a la papelera de la app (/sdcard/.prism/bin).
- v05 (gracie-explorer-v05-feat-permiso-papelera.zip): aviso de permiso al abrir (cada vez que falte) y al borrar fotos/videos (ManageMediaDialog.kt nuevo; textos en values y values-es; quitada la preferencia askedManageMediaPermission). Mover fuera de un zip usa removeZipEntries (rápido, y quita carpetas vaciadas).
- v06 (gracie-explorer-v06-fix-mover-en-zip.zip): copiar/mover dentro del mismo zip reemplazando 2+ archivos fallaba en el segundo y se perdía el archivo de destino. CopyTask vuelve a abrir el origen en cada elemento.
- v07 (gracie-explorer-v07-fix-renombrar-zip.zip): renombrar dentro de un zip sin recomprimir (ZipRemove.kt: renameZipEntries; RenameTask lo usa). "Detener" funciona; si el nombre ya existe, falla y el zip queda igual.

## Pendiente (en orden, uno por entrega)
Nada de P1 por programar; falta que ella pruebe v04.

## Hallazgos
- "Detener" no corta a mitad de un archivo o carpeta grande (comprimir, copiar, borrar); solo entre elementos.
- La ventana de "el archivo ya existe" (TaskConflictDialog) sigue solo en la pestaña de archivos.

- Cortar/pegar en la misma carpeta de un zip: la app ya lo bloquea (validateDestination). El aviso dado en v05 sobraba.

## Verificación
- v07: probado aquí (ZipRemove.kt compilado solo): archivo, carpeta con y sin entrada propia, varios a la vez, acentos, nombre repetido, detener, 70.000 archivos en 0,6 s, >4 GB. RenameTask compilado con sustitutos. Ella debe probar: renombrar un archivo y una carpeta dentro de un zip y abrirlo después.
- v06: fallo reproducido y arreglo probado con zip4j 2.11.5 (misma secuencia de llamadas, no la app). Ella debe probar: en un zip, mover dos archivos a una carpeta que ya tiene esos nombres, elegir reemplazar para todos, y revisar que quedan los nuevos.
- v05: solo releído (sin SDK de Android aquí). Ella debe probar: abrir sin el permiso (sale aviso), borrar una foto sin permiso (sale aviso), dar permiso y borrar (va a Galería); mover archivos y una carpeta fuera de un zip y revisar que desaparecen del zip.
- v04: cambio de SystemTrash solo releído. Ella debe borrar a la papelera un zip, una foto y una carpeta: zip y carpeta en la papelera de la app, foto en Galería.
- v02: ZipRemove.kt probado aquí (compilado solo): archivo, carpeta con y sin entrada propia, acentos, comentario, prefijo, zip64, >4 GB, firma APK, detener (original intacto), 70.000 archivos en 0,2 s. DeleteTask compilado con sustitutos de la app.
- Ella debe probar (v04): borrar un archivo y una carpeta dentro de un zip grande; abrir el zip después; si es un APK, firmarlo/instalarlo como suele.
- TaskProgress.kt probado con zip4j 2.11.5 compilado aquí: comprimir carpeta de 160 MB da avisos crecientes, error avisado, copia idéntica, no pisa sin permiso, borrado completo.
- El resto solo releído: app completa NO compilada ni probada en teléfono.
- Ella debe probar: comprimir una carpeta grande, copiar un video grande, extraer de un zip y borrar una carpeta con muchos archivos; la barra debe avanzar. Si alguna ventana no avanza, decir cuál.

## Decisiones y suposiciones
- Papelera propia de Mis archivos: sin acceso para otras apps (búsqueda dic 2026).
- Lo ya ocultado antes de v04 se recupera renombrando (quitar ".trashed-números-"); Android lo borra a los 30 días. No se automatizó.
- Chat 2: mandó archivos sin mensaje; se asumió seguir con lo siguiente de la lista (P1.2).

## Para retomar
- Tocados: task/{TaskProgress, CompressTask, CopyTask, DeleteTask, ApksMergeTask, ZipRemove}.kt, FilesTabContentView.kt, MainActivity.kt.
- El main que subió en el chat 2 NO tenía v01: seguir acumulando hasta que confirme.
- Siguiente paso: esperar sus pruebas (v07). Lo que queda: Hallazgos ("Detener" a mitad de archivo grande en comprimir/copiar; aviso de "archivo ya existe" solo en la pestaña de archivos).
