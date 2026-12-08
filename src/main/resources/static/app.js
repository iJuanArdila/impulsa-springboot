// Frontend básico de Impulsa: consume la API REST con fetch.
// Si la página la sirve Spring Boot (localhost:8080) se usan rutas relativas; si se abre desde
// otro servidor (IntelliJ en :63342, Live Server en :5500…) se apunta al backend en :8080 (CORS).
const BACKEND = location.port === "8080" ? "" : "http://localhost:8080";
const API = BACKEND + "/api/v1";

// Definición de cada recurso: ruta de la API, campos del formulario y columnas de la tabla.
// Los campos con "ref" se llenan con una lista desplegable traída de otro recurso (llave foránea).
const RECURSOS = {
    negocios: {
        titulo: "Negocios",
        singular: "negocio",
        campos: [
            { nombre: "nombre", etiqueta: "Nombre", requerido: true },
            { nombre: "categoria", etiqueta: "Categoría", requerido: true },
            { nombre: "descripcion", etiqueta: "Descripción", tipo: "textarea" },
            { nombre: "datosContacto", etiqueta: "Datos de contacto" },
        ],
    },
    productos: {
        titulo: "Productos",
        singular: "producto",
        campos: [
            { nombre: "nombre", etiqueta: "Nombre", requerido: true },
            { nombre: "descripcion", etiqueta: "Descripción", tipo: "textarea" },
            { nombre: "negocioId", etiqueta: "Negocio", requerido: true, ref: "negocios", texto: n => n.nombre },
        ],
    },
    publicaciones: {
        titulo: "Publicaciones",
        singular: "publicación",
        campos: [
            { nombre: "fechaPrevista", etiqueta: "Fecha prevista", tipo: "date", requerido: true },
            { nombre: "formato", etiqueta: "Formato (post, reel, historia…)", requerido: true },
            { nombre: "objetivo", etiqueta: "Objetivo", requerido: true },
            { nombre: "estado", etiqueta: "Estado", requerido: true, opciones: ["BORRADOR", "PROGRAMADA", "PUBLICADA"] },
            { nombre: "negocioId", etiqueta: "Negocio", requerido: true, ref: "negocios", texto: n => n.nombre },
        ],
    },
    metricas: {
        titulo: "Métricas",
        singular: "métrica",
        campos: [
            { nombre: "alcance", etiqueta: "Alcance", tipo: "number", requerido: true },
            { nombre: "interacciones", etiqueta: "Interacciones", tipo: "number", requerido: true },
            { nombre: "mensajesRecibidos", etiqueta: "Mensajes recibidos", tipo: "number", requerido: true },
            { nombre: "ventas", etiqueta: "Ventas", tipo: "number", requerido: true },
            {
                nombre: "publicacionId", etiqueta: "Publicación", requerido: true, ref: "publicaciones",
                texto: p => `#${p.id} · ${p.fechaPrevista} · ${p.formato}`,
            },
        ],
    },
    usuarios: {
        titulo: "Usuarios",
        singular: "usuario",
        soloLectura: true, // se registran desde la pantalla de acceso
        campos: [
            { nombre: "nombre", etiqueta: "Nombre" },
            { nombre: "email", etiqueta: "Email" },
        ],
    },
};

let recursoActual = "negocios";
let editandoId = null;
let cacheRefs = {}; // listas de negocios/publicaciones para mostrar nombres en vez de ids

// ---------- Utilidades ----------

const $ = sel => document.querySelector(sel);

$("#enlace-swagger").href = BACKEND + "/swagger-ui.html";

function el(tag, props = {}, ...hijos) {
    const nodo = document.createElement(tag);
    Object.assign(nodo, props);
    hijos.forEach(h => nodo.append(h));
    return nodo;
}

// Llama a la API y convierte las respuestas de error del GlobalExceptionHandler en un mensaje legible
async function api(ruta, opciones = {}) {
    let resp;
    try {
        resp = await fetch(API + ruta, {
            headers: { "Content-Type": "application/json" },
            ...opciones,
        });
    } catch {
        throw new Error("No se pudo conectar con el backend. ¿Está corriendo Spring Boot en localhost:8080?");
    }
    if (resp.status === 204) return null;
    const cuerpo = await resp.json().catch(() => null);
    if (!resp.ok) {
        const texto = cuerpo
            ? (cuerpo.error || Object.values(cuerpo).join("\n"))
            : (resp.status === 404 ? `No se encontró ${API + ruta}` : `Error ${resp.status}`);
        throw new Error(texto);
    }
    return cuerpo;
}

function mostrar(selector, texto, tipo) {
    const p = $(selector);
    p.textContent = texto;
    p.className = "mensaje " + (tipo || "");
}

// ---------- Sesión ----------
// Nota: la API no emite tokens; el frontend solo recuerda qué usuario hizo login.

function usuarioSesion() {
    try { return JSON.parse(sessionStorage.getItem("usuario")); } catch { return null; }
}

function iniciarSesion(usuario) {
    try { sessionStorage.setItem("usuario", JSON.stringify(usuario)); } catch { /* sin almacenamiento */ }
    entrarAlPanel(usuario);
}

function cerrarSesion() {
    try { sessionStorage.removeItem("usuario"); } catch { /* sin almacenamiento */ }
    $("#vista-panel").classList.add("oculto");
    $("#vista-acceso").classList.remove("oculto");
}

// ---------- Pantalla de acceso ----------

document.querySelectorAll("[data-acceso]").forEach(boton => {
    boton.addEventListener("click", () => {
        document.querySelectorAll("[data-acceso]").forEach(b => b.classList.toggle("activa", b === boton));
        $("#form-login").classList.toggle("oculto", boton.dataset.acceso !== "login");
        $("#form-registro").classList.toggle("oculto", boton.dataset.acceso !== "registro");
        mostrar("#mensaje-acceso", "");
    });
});

$("#form-login").addEventListener("submit", async e => {
    e.preventDefault();
    const datos = Object.fromEntries(new FormData(e.target));
    try {
        iniciarSesion(await api("/usuarios/login", { method: "POST", body: JSON.stringify(datos) }));
        e.target.reset();
    } catch (err) {
        mostrar("#mensaje-acceso", err.message, "error");
    }
});

$("#form-registro").addEventListener("submit", async e => {
    e.preventDefault();
    const datos = Object.fromEntries(new FormData(e.target));
    try {
        await api("/usuarios", { method: "POST", body: JSON.stringify(datos) });
        e.target.reset();
        document.querySelector('[data-acceso="login"]').click();
        mostrar("#mensaje-acceso", "Cuenta creada. Ya puedes iniciar sesión.", "ok");
    } catch (err) {
        mostrar("#mensaje-acceso", err.message, "error");
    }
});

$("#salir").addEventListener("click", cerrarSesion);

// ---------- Panel ----------

function entrarAlPanel(usuario) {
    $("#vista-acceso").classList.add("oculto");
    $("#vista-panel").classList.remove("oculto");
    $("#nombre-usuario").textContent = usuario.nombre;

    const menu = $("#menu");
    menu.replaceChildren(...Object.entries(RECURSOS).map(([clave, r]) => {
        const b = el("button", { textContent: r.titulo });
        b.dataset.recurso = clave;
        b.addEventListener("click", () => abrirRecurso(clave));
        return b;
    }));
    abrirRecurso(recursoActual);
}

async function abrirRecurso(clave) {
    recursoActual = clave;
    editandoId = null;
    document.querySelectorAll("#menu button").forEach(b => b.classList.toggle("activa", b.dataset.recurso === clave));
    mostrar("#mensaje-recurso", "");
    await cargarReferencias();
    pintarFormulario();
    await pintarTabla();
}

// Trae las listas que necesitan los campos con llave foránea del recurso actual
async function cargarReferencias() {
    const refs = RECURSOS[recursoActual].campos.filter(c => c.ref).map(c => c.ref);
    for (const ref of refs) {
        try { cacheRefs[ref] = await api("/" + ref); } catch { cacheRefs[ref] = []; }
    }
}

function pintarFormulario(valores = {}) {
    const r = RECURSOS[recursoActual];
    const form = $("#form-recurso");
    $("#titulo-form").textContent = r.soloLectura
        ? "Usuarios registrados"
        : (editandoId ? `Editar ${r.singular} #${editandoId}` : `Nuevo ${r.singular}`);

    if (r.soloLectura) {
        form.replaceChildren(el("p", {
            className: "vacio",
            textContent: "Los usuarios se registran desde la pantalla de acceso. La API nunca devuelve la contraseña: solo se guarda su hash.",
        }));
        return;
    }

    const campos = r.campos.map(c => {
        let control;
        if (c.ref || c.opciones) {
            const opciones = c.ref
                ? (cacheRefs[c.ref] || []).map(item => el("option", { value: item.id, textContent: c.texto(item) }))
                : c.opciones.map(o => el("option", { value: o, textContent: o }));
            control = el("select", {}, el("option", { value: "", textContent: "Selecciona…" }), ...opciones);
        } else if (c.tipo === "textarea") {
            control = el("textarea", { rows: 3 });
        } else {
            control = el("input", { type: c.tipo || "text" });
            if (c.tipo === "number") control.min = 0;
        }
        control.name = c.nombre;
        control.required = !!c.requerido;
        control.value = valores[c.nombre] ?? "";
        return el("label", { textContent: c.etiqueta }, control);
    });

    const acciones = el("div", { className: "acciones-form" },
        el("button", { type: "submit", textContent: editandoId ? "Guardar cambios" : "Crear" }));
    if (editandoId) {
        const cancelar = el("button", { type: "button", className: "secundario", textContent: "Cancelar" });
        cancelar.addEventListener("click", () => { editandoId = null; pintarFormulario(); });
        acciones.append(cancelar);
    }
    form.replaceChildren(...campos, acciones);
}

// Convierte el formulario al JSON que espera el RequestDTO (números como números, vacíos como null)
function leerFormulario() {
    const datos = {};
    for (const c of RECURSOS[recursoActual].campos) {
        const valor = $("#form-recurso").elements[c.nombre].value.trim();
        if (valor === "") datos[c.nombre] = null;
        else if (c.ref || c.tipo === "number") datos[c.nombre] = Number(valor);
        else datos[c.nombre] = valor;
    }
    return datos;
}

$("#form-recurso").addEventListener("submit", async e => {
    e.preventDefault();
    const r = RECURSOS[recursoActual];
    try {
        if (editandoId) {
            await api(`/${recursoActual}/${editandoId}`, { method: "PUT", body: JSON.stringify(leerFormulario()) });
            mostrar("#mensaje-recurso", "Registro actualizado.", "ok");
        } else {
            const creado = await api(`/${recursoActual}`, { method: "POST", body: JSON.stringify(leerFormulario()) });
            mostrar("#mensaje-recurso", `Registro creado con id ${creado.id}.`, "ok");
        }
        editandoId = null;
        pintarFormulario();
        await pintarTabla();
    } catch (err) {
        mostrar("#mensaje-recurso", err.message, "error");
    }
});

async function pintarTabla() {
    const r = RECURSOS[recursoActual];
    const tabla = $("#tabla");
    $("#titulo-tabla").textContent = r.titulo;

    let filas;
    try {
        filas = await api("/" + recursoActual);
    } catch (err) {
        tabla.replaceChildren(el("caption", { className: "mensaje error", textContent: err.message }));
        return;
    }

    const encabezado = el("tr", {},
        el("th", { textContent: "Id" }),
        ...r.campos.map(c => el("th", { textContent: c.etiqueta })),
        ...(r.soloLectura ? [] : [el("th")]));

    if (filas.length === 0) {
        tabla.replaceChildren(el("thead", {}, encabezado),
            el("tbody", {}, el("tr", {}, el("td", { className: "vacio", colSpan: r.campos.length + 2, textContent: "Aún no hay registros." }))));
        return;
    }

    const cuerpo = filas.map(fila => {
        const celdas = r.campos.map(c => el("td", { textContent: textoCelda(c, fila[c.nombre]) }));
        const tr = el("tr", {}, el("td", { textContent: fila.id }), ...celdas);
        if (!r.soloLectura) {
            const editar = el("button", { className: "secundario chico", textContent: "Editar" });
            editar.addEventListener("click", () => {
                editandoId = fila.id;
                pintarFormulario(fila);
                mostrar("#mensaje-recurso", "");
            });
            const borrar = el("button", { className: "peligro chico", textContent: "Eliminar" });
            borrar.addEventListener("click", () => eliminar(fila.id));
            tr.append(el("td", { className: "acciones" }, editar, borrar));
        }
        return tr;
    });

    tabla.replaceChildren(el("thead", {}, encabezado), el("tbody", {}, ...cuerpo));
}

// En las llaves foráneas muestra el nombre del negocio/publicación en lugar del id
function textoCelda(campo, valor) {
    if (valor == null) return "";
    if (campo.ref) {
        const item = (cacheRefs[campo.ref] || []).find(x => x.id === valor);
        return item ? campo.texto(item) : `#${valor}`;
    }
    return valor;
}

async function eliminar(id) {
    const r = RECURSOS[recursoActual];
    if (!confirm(`¿Eliminar ${r.singular} #${id}?`)) return;
    try {
        await api(`/${recursoActual}/${id}`, { method: "DELETE" });
        mostrar("#mensaje-recurso", `Registro #${id} eliminado.`, "ok");
        if (editandoId === id) { editandoId = null; pintarFormulario(); }
        await pintarTabla();
    } catch (err) {
        mostrar("#mensaje-recurso", err.message, "error");
    }
}

// Si ya había una sesión abierta en esta pestaña, entra directo al panel
const sesion = usuarioSesion();
if (sesion) entrarAlPanel(sesion);
