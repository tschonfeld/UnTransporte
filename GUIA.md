# Guía corta: probar la app y publicarla

## A. Instalar la app en tu celular (5 minutos)
1. En el celular, abrí https://github.com/tschonfeld/UnTransporte/releases.
2. En la versión más nueva, tocá **UnTransporte.apk** para descargarlo.
3. Abrí el archivo descargado. Android va a decir que no permite instalar apps de esta fuente: tocá **Configuración**, activá **Permitir de esta fuente**, volvé y tocá **Instalar**.
4. Si aparece Google Play Protect diciendo "app desconocida", tocá **Más detalles → Instalar de todas formas** (pasa con toda app que no viene de Play).

Cada vez que haya un cambio, GitHub arma una versión nueva sola (tarda unos 10 minutos). Para actualizar, repetí los pasos.

## B. Publicar en Google Play (solo vos podés hacer esto)
1. **Cuenta de desarrollador:** https://play.google.com/console/signup → cuenta **Personal** → pagás USD 25 una sola vez (tarjeta de débito o crédito) → verificás identidad con tu DNI. Puede tardar unos días.
2. **Crear la app:** "Crear app" → nombre *Un Transporte*, idioma Español (Latinoamérica), App, Gratis.
3. **Ficha y formularios:** copiá los textos de `play/ficha.md` y subí las imágenes de la carpeta `play/`.
4. **Política de privacidad:** pegá la dirección pública de la política (te la doy publicada).
5. **Prueba cerrada (obligatoria para cuentas personales nuevas):** Prueba → Prueba cerrada → crear versión → subir **UnTransporte-play.aab** (de Releases). Aceptá **Firma de apps de Google Play** cuando lo ofrezca. Agregá los mails de **12 personas** como testers; tienen que aceptar la invitación, instalar la app y quedarse anotadas **14 días seguidos**.
6. **Pedir producción:** pasados los 14 días, en el Panel aparece **Solicitar acceso a producción**. Respondés tres preguntas cortas y Google revisa (hasta 7 días).
7. Con el acceso aprobado: Producción → crear versión → subir el .aab más nuevo → enviar a revisión.

## C. La clave de firma (hacelo antes del paso B.5)
Google Play reconoce tus actualizaciones por una clave de firma. Ya está creada, pero por seguridad no está en el repositorio: hay que cargarla en GitHub una sola vez, desde la compu.
1. Abrí https://github.com/tschonfeld/UnTransporte/settings/secrets/actions/new
2. Name: `CLAVE_JKS`. Secret: pegá todo el texto del archivo `CLAVE_JKS.txt` (te lo pasé en la carpeta *clave-firma* del proyecto). **Add secret**.
3. Repetí con Name: `CLAVE_PASS` y como Secret la contraseña que figura en `LEEME-clave.txt`.
4. En la pestaña **Actions** → *Compilar app* → **Run workflow**. Desde esa versión, el .aab sale firmado para Play.

Guardá también una copia de `subida.jks` y su contraseña en un lugar seguro (por ejemplo tu Google Drive). **No la subas al repositorio ni la compartas.** Si se pierde, con la Firma de apps de Google Play se puede pedir un reemplazo al soporte de Play, pero lleva días.

Nota: las versiones compiladas antes de cargar la clave usan una firma de prueba. Si instalaste una de esas, para pasar a una firmada hay que desinstalarla primero.
