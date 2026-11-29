# Estructura del Repositorio

**Sistema de Gestión de Inventario — Cadena de Almacenes | Grupo 214**

```
Trabajo_Final_Grupo214/
├── README.md
├── docker-compose.yml          # MongoDB + backend para desarrollo local
├── render.yaml                 # Blueprint de despliegue del backend en Render
├── docs/
│   ├── 01-modulos.md
│   ├── 02-arquitectura.md
│   ├── 03-estructura-repositorio.md
│   ├── 04-api.md               # Referencia de endpoints REST
│   ├── 05-despliegue.md        # Ejecución local y despliegue online paso a paso
│   └── Documentacion-Tecnica-Grupo214.docx
├── database/
│   ├── esquema-base-datos.md   # Colecciones, campos, claves e índices
│   └── init-mongo.js           # Script opcional: colecciones con validación + índices
├── backend/                    # API REST (Java 17 + Spring Boot 3)
│   ├── pom.xml
│   ├── Dockerfile
│   ├── .env.example
│   └── src/
│       ├── main/java/com/grupo214/inventario/
│       │   ├── InventarioApplication.java
│       │   ├── config/         # SecurityConfig (JWT, CORS), DataSeeder (datos iniciales)
│       │   ├── security/       # JwtService, JwtAuthFilter, AuthContext (regla 7)
│       │   ├── model/          # Documentos MongoDB (una clase por colección) + Enums
│       │   ├── repository/     # Spring Data MongoDB (una interfaz por colección)
│       │   ├── dto/            # Objetos request/response de la API
│       │   ├── service/        # Lógica de negocio (movimientos, alertas, órdenes, reportes, Brevo)
│       │   ├── controller/     # Endpoints REST
│       │   ├── scheduler/      # Tareas programadas (vencimientos, reintento de emails)
│       │   └── exception/      # Manejo global de errores
│       ├── main/resources/application.yml
│       └── test/               # Pruebas unitarias
└── frontend/                   # Aplicación web (React + Vite, JavaScript)
    ├── package.json
    ├── vercel.json
    ├── .env.example
    └── src/
        ├── pages/              # Una pantalla por módulo
        ├── components/         # Layout, Modal, formularios de movimientos, UI común
        ├── context/            # AuthContext (sesión y rol)
        ├── services/           # Cliente HTTP de la API (api.js)
        ├── utils/              # Formatos y exportación CSV
        └── styles/             # Hoja de estilos responsive
```

## Correspondencia con la arquitectura en capas

| Capa (docs/02-arquitectura.md) | Ubicación |
|---|---|
| Controller | `backend/.../controller` |
| Service | `backend/.../service` |
| Repository | `backend/.../repository` |
| Model / DTO | `backend/.../model` y `backend/.../dto` |

La interfaz `CRUD<T>` del diagrama UML se implementa mediante `MongoRepository<T, ID>` de Spring Data,
que ya provee `save`, `deleteById`, `findById` y `findAll`.
