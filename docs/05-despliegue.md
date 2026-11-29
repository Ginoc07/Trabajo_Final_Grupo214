# Ejecución local y despliegue online

**Sistema de Gestión de Inventario — Grupo 214**

Arquitectura de despliegue: **Vercel** (frontend) → **Render** (backend Spring Boot en Docker) → **MongoDB Atlas** (base de datos)
y **Brevo** (emails). Todos tienen plan gratuito suficiente para este proyecto.

## 1. Ejecución local

Requisitos: Java 17+, Maven 3.9+, Node 18+ y MongoDB (local o Docker).

**Opción A — Docker (backend + MongoDB):**

```bash
docker compose up --build        # API en http://localhost:8080
cd frontend
cp .env.example .env             # VITE_API_URL=http://localhost:8080
npm install
npm run dev                      # Web en http://localhost:5173
```

**Opción B — sin Docker:**

```bash
# 1) MongoDB corriendo en localhost:27017  (o definir MONGODB_URI con la cadena de Atlas)
cd backend
mvn spring-boot:run              # API en http://localhost:8080
# 2) Frontend, igual que arriba
```

**Primer inicio:** si la base está vacía, `DataSeeder` crea el administrador y datos de demostración:

| Usuario | Email | Contraseña |
|---|---|---|
| Administrador central | `admin@inventario.com` | `Admin1234!` (o `ADMIN_PASSWORD`) |
| Encargado Sucursal Centro / Norte / Sur | `encargado.centro@inventario.com`, `encargado.norte@…`, `encargado.sur@…` | `Encargado1234!` |

> Cambiar estas contraseñas antes de usar el sistema fuera de una demostración. Para no cargar datos de ejemplo, usar `SEED_DEMO_DATA=false`.

Pruebas del backend: `mvn test`.

## 2. Base de datos: MongoDB Atlas

1. Crear cuenta en <https://www.mongodb.com/cloud/atlas> y un cluster **M0 (gratis)**.
2. **Database Access → Add New Database User**: usuario y contraseña (guardarlos).
3. **Network Access → Add IP Address → Allow access from anywhere (`0.0.0.0/0`)**: Render usa IPs dinámicas en el plan gratuito.
4. **Database → Connect → Drivers**: copiar la cadena y completar usuario/clave y el nombre de la base (`/inventario`):
   `mongodb+srv://USUARIO:CLAVE@cluster0.xxxxx.mongodb.net/inventario?retryWrites=true&w=majority`
5. (Opcional) Crear colecciones con validación e índices antes del primer arranque: `mongosh "<cadena>" database/init-mongo.js`.
   Si no se ejecuta, el backend crea los índices solo.

## 3. Brevo (emails de alertas)

1. Crear cuenta en <https://www.brevo.com>.
2. **Senders, Domains & Dedicated IPs → Senders → Add a sender**: agregar un email remitente y **verificarlo** (llega un correo de confirmación).
3. **SMTP & API → API Keys → Generate a new API key** y copiarla.
4. Guardar `BREVO_API_KEY` y `BREVO_SENDER_EMAIL` en el backend (paso siguiente). Sin estas variables el sistema funciona igual, pero no envía emails (las alertas se registran igualmente y quedan "Pendiente").
5. Para que lleguen emails reales, los usuarios del sistema deben tener un email real (Usuarios → Editar).

## 4. Backend en Render

**Opción A — Blueprint (usa `render.yaml`):** Render → **New → Blueprint** → elegir el repositorio → completar las variables marcadas.

**Opción B — manual:** **New → Web Service** → repositorio → *Runtime:* Docker · *Root Directory:* `backend` · *Dockerfile Path:* `./Dockerfile` · *Health Check Path:* `/api/health` · *Instance:* Free.

Variables de entorno (ver `backend/.env.example`):

| Variable | Valor |
|---|---|
| `MONGODB_URI` | Cadena de conexión de Atlas |
| `JWT_SECRET` | Texto aleatorio de 32+ caracteres (`openssl rand -base64 48`) |
| `CORS_ALLOWED_ORIGINS` | URL del frontend en Vercel (ej. `https://inventario-g214.vercel.app`). Se puede cargar después de desplegar el frontend |
| `BREVO_API_KEY`, `BREVO_SENDER_EMAIL` | Datos de Brevo (opcional) |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | Administrador inicial |
| `SEED_DEMO_DATA` | `true` para datos de ejemplo, `false` para base limpia |

Al terminar, abrir `https://<tu-servicio>.onrender.com/api/health` → debe responder `{"status":"UP"}`.

> **Plan gratuito de Render:** el servicio se duerme tras ~15 minutos sin tráfico y el primer acceso tarda ~30–60 s. Además, la verificación automática diaria de vencimientos (08:00) solo corre si el servicio está despierto: puede ejecutarse a mano desde **Alertas → Verificar vencimientos**, o mantener el servicio activo con un ping periódico a `/api/health` (por ejemplo con cron-job.org o UptimeRobot).

## 5. Frontend en Vercel

1. <https://vercel.com> → **Add New → Project** → importar el repositorio.
2. **Root Directory:** `frontend` · **Framework Preset:** Vite (detecta `npm run build` y `dist`).
3. **Environment Variables:** `VITE_API_URL` = URL del backend en Render (sin `/` final).
4. **Deploy**. Cada `git push` a la rama principal redespliega automáticamente.
5. Volver a Render y completar `CORS_ALLOWED_ORIGINS` con la URL final de Vercel (sin `/` final; si hay varias, separarlas con coma). Render reinicia el servicio.

## 6. Verificación

1. Abrir la URL de Vercel e ingresar con el administrador.
2. **Panel:** deben verse indicadores y alertas (con datos de ejemplo).
3. **Movimientos → Registrar movimiento:** hacer una salida mayor al stock → debe rechazarse (regla 1).
4. **Stock → Mínimo:** fijar un mínimo cercano al stock y registrar una salida → aparece una alerta (y llega el email si Brevo está configurado).
5. Ingresar como encargado y comprobar que solo ve su sucursal.

## 7. Problemas frecuentes

| Síntoma | Causa probable |
|---|---|
| "No se pudo conectar con el servidor" | Render dormido (esperar y reintentar) o `VITE_API_URL` incorrecta |
| Error CORS en la consola del navegador | `CORS_ALLOWED_ORIGINS` no coincide exactamente con la URL de Vercel |
| El backend no arranca: *JWT_SECRET debe tener al menos 32 caracteres* | Secreto demasiado corto |
| El backend no conecta a Mongo | IP no habilitada en Atlas (`0.0.0.0/0`), usuario/clave mal escritos o caracteres especiales sin codificar en la URI |
| Las alertas quedan en "Email: Pendiente" | Falta `BREVO_API_KEY`/`BREVO_SENDER_EMAIL` o el remitente no está verificado en Brevo |
