// Frontend básico de Impulsa: consume la API REST con fetch.
// Si la página la sirve Spring Boot (localhost:8080) se usan rutas relativas; si se abre desde
// otro servidor (IntelliJ en :63342, Live Server en :5500…) se apunta al backend en :8080 (CORS).
const BACKEND = location.port === "8080" ? "" : "http://localhost:8080";
const API = BACKEND + "/api/v1";

// Los 4 objetivos de marketing (RF04), iguales al enum ObjetivoMarketing del backend
const OBJETIVOS = [
    { valor: "AUMENTAR_CONSULTAS", texto: "Aumentar las consultas" },
    { valor: "PROMOCIONAR_PRODUCTOS", texto: "Promocionar productos" },
    { valor: "MEJORAR_INTERACCION", texto: "Mejorar la interacción" },
    { valor: "INCREMENTAR_VENTAS", texto: "Incrementar las ventas" },
];

// Definición de cada recurso: ruta de la API, campos del formulario y columnas de la tabla.
// Los campos con "ref" se llenan con una lista desplegable traída de otro recurso (llave foránea).
// "opciones" es una lista fija: textos sueltos o { valor, texto } cuando lo que se muestra difiere de lo que se envía.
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
        publicacionDe: fila => fila.id, // habilita el botón "Analizar"
        // Dos formularios: contenido por subir (programar) y contenido que ya está en redes (registrar)
        modos: {
            programar: {
                pestana: "Programar",
                titulo: "Programar publicación",
                ayuda: "Para contenido que todavía no se ha subido. La fecha debe ser hoy o una fecha futura.",
                fecha: "min",
                estados: ["PROGRAMADA", "BORRADOR"],
            },
            existente: {
                pestana: "Ya publicada",
                titulo: "Registrar publicación ya subida",
                ayuda: "Para contenido que ya está en redes. Después podrás registrar sus métricas.",
                fecha: "max",
                estados: ["PUBLICADA"],
            },
        },
        campos: [
            { nombre: "fechaPrevista", etiqueta: "Fecha prevista", tipo: "date", requerido: true },
            { nombre: "formato", etiqueta: "Formato (post, reel, historia…)", requerido: true },
            { nombre: "objetivo", etiqueta: "Objetivo", requerido: true, opciones: OBJETIVOS },
            { nombre: "estado", etiqueta: "Estado", requerido: true, opciones: ["BORRADOR", "PROGRAMADA", "PUBLICADA"] },
            { nombre: "negocioId", etiqueta: "Negocio", requerido: true, ref: "negocios", texto: n => n.nombre },
        ],
    },
    metricas: {
        titulo: "Métricas",
        singular: "métrica",
        publicacionDe: fila => fila.publicacionId,
        campos: [
            { nombre: "alcance", etiqueta: "Alcance", tipo: "number", requerido: true },
            { nombre: "interacciones", etiqueta: "Interacciones", tipo: "number", requerido: true },
            { nombre: "mensajesRecibidos", etiqueta: "Mensajes recibidos", tipo: "number", requerido: true },
            { nombre: "ventas", etiqueta: "Ventas", tipo: "number", requerido: true },
            {
                nombre: "publicacionId", etiqueta: "Publicación (solo las ya publicadas)", requerido: true, ref: "publicaciones",
                texto: p => `#${p.id} · ${p.fechaPrevista} · ${p.formato}`,
                // Un video que aún no se ha subido no puede tener alcance, interacciones ni ventas
                filtro: p => p.estado === "PUBLICADA",
                sinOpciones: "Aún no hay publicaciones publicadas. Regístrala en Publicaciones → Ya publicada, o marca una programada como publicada.",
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
let modoActual = "programar"; // formulario activo en recursos con "modos" (publicaciones)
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

// Llama a la API y convierte las respuestas de error del GlobalExceptionHandler en un mensaje legible.
// Con sesión iniciada envía X-Usuario-Id: el backend solo devuelve los negocios de ese usuario.
async function api(ruta, opciones = {}) {
    const headers = { "Content-Type": "application/json" };
    const usuario = usuarioSesion();
    if (usuario) headers["X-Usuario-Id"] = usuario.id;
    let resp;
    try {
        resp = await fetch(API + ruta, { headers, ...opciones });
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
    cacheRefs = {}; // que el siguiente usuario no vea las listas del anterior
    mostrar("#mensaje-acceso", ""); // sin mensajes viejos ("Cuenta creada…") en la pantalla de acceso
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
    const analisis = el("button", { textContent: "Análisis" });
    analisis.dataset.recurso = "analisis";
    analisis.addEventListener("click", abrirAnalisis);
    const calendario = el("button", { textContent: "Calendario" });
    calendario.dataset.recurso = "calendario";
    calendario.addEventListener("click", abrirCalendario);
    const ideas = el("button", { textContent: "Ideas" });
    ideas.dataset.recurso = "ideas";
    ideas.addEventListener("click", abrirIdeas);
    menu.append(calendario, analisis, ideas);
    abrirRecurso(recursoActual);
}

const VISTAS = ["#vista-crud", "#vista-analisis", "#vista-calendario", "#vista-ideas"];

// Muestra solo la vista indicada y oculta las demás
function mostrarVista(selector) {
    VISTAS.forEach(v => $(v).classList.toggle("oculto", v !== selector));
}

function marcarMenu(clave) {
    document.querySelectorAll("#menu button").forEach(b => b.classList.toggle("activa", b.dataset.recurso === clave));
}

async function abrirRecurso(clave) {
    recursoActual = clave;
    editandoId = null;
    modoActual = "programar";
    mostrarVista("#vista-crud");
    marcarMenu(clave);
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

    const modo = r.modos?.[modoActual];
    if (modo && !editandoId) $("#titulo-form").textContent = modo.titulo;

    if (r.soloLectura) {
        form.replaceChildren(el("p", {
            className: "vacio",
            textContent: "Los usuarios se registran desde la pantalla de acceso. La API nunca devuelve la contraseña: solo se guarda su hash.",
        }));
        return;
    }

    const avisos = [];
    const campos = r.campos.map(c => {
        let control;
        if (c.ref || c.opciones) {
            const opciones = c.ref
                ? (cacheRefs[c.ref] || []).filter(c.filtro || (() => true))
                    .map(item => el("option", { value: item.id, textContent: c.texto(item) }))
                : c.opciones.map(opcion)
                    .filter(o => !(modo && c.nombre === "estado") || modo.estados.includes(o.valor))
                    .map(o => el("option", { value: o.valor, textContent: o.texto }));
            if (opciones.length === 0 && c.sinOpciones) avisos.push(c.sinOpciones);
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
        // En cada modo la fecha queda limitada: futura para programar, pasada para lo ya subido
        if (modo && c.tipo === "date") control[modo.fecha] = fechaISO(new Date());
        if (modo && c.nombre === "estado" && !control.value) control.value = modo.estados[0];
        return el("label", { textContent: c.etiqueta }, control);
    });

    const acciones = el("div", { className: "acciones-form" },
        el("button", { type: "submit", textContent: editandoId ? "Guardar cambios" : "Crear" }));
    if (editandoId) {
        const cancelar = el("button", { type: "button", className: "secundario", textContent: "Cancelar" });
        cancelar.addEventListener("click", () => { editandoId = null; pintarFormulario(); });
        acciones.append(cancelar);
    }
    const encabezado = [];
    if (modo) {
        const pestanas = el("div", { className: "pestanas" }, ...Object.entries(r.modos).map(([clave, m]) => {
            const b = el("button", { type: "button", className: "pestana" + (clave === modoActual ? " activa" : ""), textContent: m.pestana });
            b.addEventListener("click", () => {
                const actuales = leerFormulario();
                modoActual = clave;
                // Al cambiar de pestaña el estado se elige de nuevo; el resto de datos se conserva
                pintarFormulario({ ...actuales, estado: null });
            });
            return b;
        }));
        encabezado.push(pestanas, el("p", { className: "ayuda", textContent: modo.ayuda }));
    }
    const mensajes = avisos.map(a => el("p", { className: "mensaje error", textContent: a }));
    form.replaceChildren(...encabezado, ...mensajes, ...campos, acciones);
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
                if (r.modos) modoActual = fila.estado === "PUBLICADA" ? "existente" : "programar";
                pintarFormulario(fila);
                mostrar("#mensaje-recurso", "");
            });
            const borrar = el("button", { className: "peligro chico", textContent: "Eliminar" });
            borrar.addEventListener("click", () => eliminar(fila.id));
            const acciones = el("td", { className: "acciones" });
            if (r.modos && fila.estado !== "PUBLICADA") {
                const publicar = el("button", { className: "chico", textContent: "Marcar publicada" });
                publicar.addEventListener("click", () => marcarPublicada(fila));
                acciones.append(publicar);
            }
            if (r.publicacionDe) {
                const analizar = el("button", { className: "chico", textContent: "Analizar" });
                analizar.addEventListener("click", () => verAnalisisPublicacion(r.publicacionDe(fila)));
                acciones.append(analizar);
            }
            acciones.append(editar, borrar);
            tr.append(acciones);
        }
        return tr;
    });

    tabla.replaceChildren(el("thead", {}, encabezado), el("tbody", {}, ...cuerpo));
}

const opcion = o => (typeof o === "string" ? { valor: o, texto: o } : o);

// En las llaves foráneas muestra el nombre del negocio/publicación en lugar del id,
// y en las opciones fijas el texto legible (p. ej. "Incrementar las ventas" en vez de INCREMENTAR_VENTAS)
function textoCelda(campo, valor) {
    if (valor == null) return "";
    if (campo.opciones) return campo.opciones.map(opcion).find(o => o.valor === valor)?.texto ?? valor;
    if (campo.ref) {
        const item = (cacheRefs[campo.ref] || []).find(x => x.id === valor);
        return item ? campo.texto(item) : `#${valor}`;
    }
    return valor;
}

// Cuando el contenido programado ya se subió: pasa a PUBLICADA (con fecha de hoy si estaba en el futuro)
async function marcarPublicada(fila) {
    const hoy = fechaISO(new Date());
    const datos = { ...fila, estado: "PUBLICADA", fechaPrevista: fila.fechaPrevista > hoy ? hoy : fila.fechaPrevista };
    delete datos.id;
    try {
        await api(`/publicaciones/${fila.id}`, { method: "PUT", body: JSON.stringify(datos) });
        mostrar("#mensaje-recurso", `Publicación #${fila.id} marcada como publicada. Ya puedes registrar sus métricas.`, "ok");
        await pintarTabla();
    } catch (err) {
        mostrar("#mensaje-recurso", err.message, "error");
    }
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

// ---------- Análisis (RF09 a RF12) ----------

const RENDIMIENTO = { ALTO: "Alto", MEDIO: "Medio", BAJO: "Bajo", SIN_DATOS: "Sin datos" };

const num = n => (n == null ? "—" : Number(n).toLocaleString("es-CO"));
const pct = n => (n == null ? "—" : `${Number(n).toFixed(1)}%`);

function etiquetaRendimiento(valor) {
    return el("span", { className: "etiqueta " + valor.toLowerCase(), textContent: RENDIMIENTO[valor] || valor });
}

function listaRecomendaciones(textos) {
    return textos.map(t => el("li", { textContent: t }));
}

// Arma una tabla a partir de columnas [{ titulo, valor: fila => texto o nodo }]
function llenarTabla(tabla, columnas, filas, textoVacio) {
    const encabezado = el("tr", {}, ...columnas.map(c => el("th", { textContent: c.titulo })));
    const cuerpo = filas.length
        ? filas.map(f => el("tr", {}, ...columnas.map(c => el("td", {}, c.valor(f) ?? ""))))
        : [el("tr", {}, el("td", { className: "vacio", colSpan: columnas.length, textContent: textoVacio }))];
    tabla.replaceChildren(el("thead", {}, encabezado), el("tbody", {}, ...cuerpo));
}

function botonVer(publicacionId) {
    const b = el("button", { className: "secundario chico", textContent: "Ver" });
    b.addEventListener("click", () => verAnalisisPublicacion(publicacionId));
    return b;
}

async function abrirAnalisis() {
    mostrarVista("#vista-analisis");
    marcarMenu("analisis");
    mostrar("#mensaje-analisis", "");

    let negocios = [];
    try { negocios = await api("/negocios"); } catch (err) { mostrar("#mensaje-analisis", err.message, "error"); }
    const select = $("#an-negocio");
    const anterior = select.value;
    select.replaceChildren(...negocios.map(n => el("option", { value: n.id, textContent: n.nombre })));
    if (negocios.some(n => String(n.id) === anterior)) select.value = anterior;

    if (negocios.length === 0) {
        $("#an-resultados").classList.add("oculto");
        mostrar("#mensaje-analisis", "Primero registra un negocio con publicaciones y métricas.");
        return;
    }
    await analizarNegocio();
}

function consultaPeriodo() {
    const params = new URLSearchParams();
    if ($("#an-desde").value) params.set("desde", $("#an-desde").value);
    if ($("#an-hasta").value) params.set("hasta", $("#an-hasta").value);
    return params;
}

async function analizarNegocio() {
    const id = $("#an-negocio").value;
    if (!id) return;
    const periodo = consultaPeriodo();
    try {
        const [estadisticas, historial] = await Promise.all([
            api(`/negocios/${id}/estadisticas?${periodo}`),
            api(`/negocios/${id}/historial?${periodo}`),
        ]);
        mostrar("#mensaje-analisis", "");
        pintarEstadisticas(estadisticas);
        pintarHistorial(historial);
        await pintarComparacion();
        $("#an-resultados").classList.remove("oculto");
    } catch (err) {
        $("#an-resultados").classList.add("oculto");
        mostrar("#mensaje-analisis", err.message, "error");
    }
}

function pintarEstadisticas(e) {
    const indicadores = [
        ["Publicaciones", `${e.publicacionesConMetricas} / ${e.publicaciones}`, "con métricas / total"],
        ["Alcance", num(e.alcanceTotal), "personas alcanzadas"],
        ["Interacciones", num(e.interaccionesTotal), "me gusta, comentarios…"],
        ["Mensajes", num(e.mensajesTotal), "consultas recibidas"],
        ["Ventas", num(e.ventasTotal), "ventas asociadas"],
        ["Tasa de interacción", pct(e.tasaInteraccionPromedio), "interacciones / alcance"],
        ["Tasa de conversión", pct(e.tasaConversionPromedio), "ventas / mensajes"],
    ];
    $("#an-indicadores").replaceChildren(...indicadores.map(([titulo, valor, ayuda]) =>
        el("div", { className: "indicador" },
            el("span", { className: "indicador-titulo", textContent: titulo }),
            el("strong", { textContent: valor }),
            el("small", { textContent: ayuda }))));

    $("#an-recomendaciones").replaceChildren(...listaRecomendaciones(e.recomendaciones));

    llenarTabla($("#an-formatos"), [
        { titulo: "Formato", valor: f => f.formato },
        { titulo: "Publicaciones", valor: f => num(f.publicaciones) },
        { titulo: "Interacción promedio", valor: f => pct(f.tasaInteraccionPromedio) },
        { titulo: "Ventas", valor: f => num(f.ventas) },
    ], e.porFormato, "Sin publicaciones con métricas.");

    const m = e.mejorPublicacion;
    $("#an-mejor").replaceChildren(m
        ? el("div", { className: "mejor" },
            el("p", {}, el("strong", { textContent: `#${m.publicacionId} · ${m.formato}` }), ` — ${m.fechaPrevista}`),
            el("p", { className: "vacio", textContent: m.objetivo }),
            el("p", {}, "Interacción ", el("strong", { textContent: pct(m.tasaInteraccion) }),
                " · Conversión ", el("strong", { textContent: pct(m.tasaConversion) }), " ", etiquetaRendimiento(m.rendimiento)),
            botonVer(m.publicacionId))
        : el("p", { className: "vacio", textContent: "Aún no hay publicaciones con métricas." }));
}

async function pintarComparacion() {
    const criterio = $("#an-criterio").value;
    const periodo = consultaPeriodo();
    periodo.set("criterio", criterio);
    try {
        const ranking = await api(`/negocios/${$("#an-negocio").value}/comparacion?${periodo}`);
        llenarTabla($("#an-comparacion"), [
            { titulo: "#", valor: f => String(ranking.indexOf(f) + 1) },
            { titulo: "Fecha", valor: f => f.fechaPrevista },
            { titulo: "Formato", valor: f => f.formato },
            { titulo: "Alcance", valor: f => num(f.alcance) },
            { titulo: "Interacciones", valor: f => num(f.interacciones) },
            { titulo: "Mensajes", valor: f => num(f.mensajesRecibidos) },
            { titulo: "Ventas", valor: f => num(f.ventas) },
            { titulo: "T. interacción", valor: f => pct(f.tasaInteraccion) },
            { titulo: "T. conversión", valor: f => pct(f.tasaConversion) },
            { titulo: "Rendimiento", valor: f => etiquetaRendimiento(f.rendimiento) },
        ], ranking, "Sin publicaciones con métricas para comparar.");
    } catch (err) {
        mostrar("#mensaje-analisis", err.message, "error");
    }
}

function pintarHistorial(historial) {
    llenarTabla($("#an-historial"), [
        { titulo: "Fecha", valor: f => f.fechaPrevista },
        { titulo: "Formato", valor: f => f.formato },
        { titulo: "Objetivo", valor: f => f.objetivo },
        { titulo: "Estado", valor: f => f.estado },
        { titulo: "Mediciones", valor: f => num(f.mediciones) },
        { titulo: "T. interacción", valor: f => pct(f.tasaInteraccion) },
        { titulo: "Rendimiento", valor: f => etiquetaRendimiento(f.rendimiento) },
        { titulo: "", valor: f => botonVer(f.publicacionId) },
    ], historial, "No hay publicaciones en este periodo.");
}

async function verAnalisisPublicacion(publicacionId) {
    const contenido = $("#contenido-dialogo");
    try {
        const a = await api(`/publicaciones/${publicacionId}/analisis`);
        const datos = [
            ["Alcance", num(a.alcance)], ["Interacciones", num(a.interacciones)],
            ["Mensajes", num(a.mensajesRecibidos)], ["Ventas", num(a.ventas)],
            ["Tasa de interacción", pct(a.tasaInteraccion)], ["Tasa de mensajes", pct(a.tasaMensajes)],
            ["Tasa de conversión", pct(a.tasaConversion)], ["Mediciones registradas", num(a.mediciones)],
        ];
        contenido.replaceChildren(
            el("h2", {}, `Publicación #${a.publicacionId} · ${a.formato} `, etiquetaRendimiento(a.rendimiento)),
            el("p", { className: "vacio", textContent: `${a.fechaPrevista} · ${a.estado} · Objetivo: ${a.objetivo}` }),
            el("dl", { className: "datos" }, ...datos.flatMap(([k, v]) => [el("dt", { textContent: k }), el("dd", { textContent: v })])),
            el("h3", { textContent: "Recomendaciones" }),
            el("ul", { className: "recomendaciones" }, ...listaRecomendaciones(a.recomendaciones)));
    } catch (err) {
        contenido.replaceChildren(el("p", { className: "mensaje error", textContent: err.message }));
    }
    $("#dialogo-analisis").showModal();
}

$("#an-analizar").addEventListener("click", analizarNegocio);
$("#an-negocio").addEventListener("change", analizarNegocio);
$("#an-criterio").addEventListener("change", pintarComparacion);

// ---------- Calendario de publicaciones (RF06) ----------

let mesCalendario = primerDiaDelMes(new Date());
let publicacionesCalendario = [];

function primerDiaDelMes(fecha) {
    return new Date(fecha.getFullYear(), fecha.getMonth(), 1);
}

// "2026-12-09" en hora local (toISOString usaría UTC y podría dar el día anterior)
function fechaISO(fecha) {
    const dos = n => String(n).padStart(2, "0");
    return `${fecha.getFullYear()}-${dos(fecha.getMonth() + 1)}-${dos(fecha.getDate())}`;
}

async function abrirCalendario() {
    mostrarVista("#vista-calendario");
    marcarMenu("calendario");
    mostrar("#mensaje-calendario", "");

    let negocios = [];
    try {
        [negocios, publicacionesCalendario] = await Promise.all([api("/negocios"), api("/publicaciones")]);
    } catch (err) {
        mostrar("#mensaje-calendario", err.message, "error");
        return;
    }
    const select = $("#cal-negocio");
    const anterior = select.value;
    select.replaceChildren(...negocios.map(n => el("option", { value: n.id, textContent: n.nombre })));
    if (negocios.some(n => String(n.id) === anterior)) select.value = anterior;
    if (negocios.length === 0) {
        mostrar("#mensaje-calendario", "Primero registra un negocio y sus publicaciones.");
    }
    pintarCalendario();
}

function pintarCalendario() {
    const negocioId = Number($("#cal-negocio").value);
    const anio = mesCalendario.getFullYear();
    const mes = mesCalendario.getMonth();
    $("#cal-mes").textContent = mesCalendario.toLocaleDateString("es-CO", { month: "long", year: "numeric" });

    // Publicaciones del negocio agrupadas por fecha prevista
    const porFecha = {};
    publicacionesCalendario
        .filter(p => p.negocioId === negocioId)
        .forEach(p => (porFecha[p.fechaPrevista] ??= []).push(p));

    // La grilla va del lunes de la semana del día 1 al domingo de la semana del último día
    const lunesAntes = d => (d.getDay() + 6) % 7; // días desde el lunes anterior
    const primero = new Date(anio, mes, 1);
    const ultimo = new Date(anio, mes + 1, 0);
    const inicio = new Date(anio, mes, 1 - lunesAntes(primero));
    const fin = new Date(anio, mes, ultimo.getDate() + 6 - lunesAntes(ultimo));
    const hoy = fechaISO(new Date());

    const celdas = ["Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom"]
        .map(d => el("div", { className: "dia-semana", textContent: d }));
    for (let dia = new Date(inicio); dia <= fin; dia.setDate(dia.getDate() + 1)) {
        const iso = fechaISO(dia);
        const clases = ["dia"];
        if (dia.getMonth() !== mes) clases.push("fuera");
        if (iso === hoy) clases.push("hoy");
        const eventos = (porFecha[iso] || []).map(p => {
            const objetivo = OBJETIVOS.find(o => o.valor === p.objetivo)?.texto ?? p.objetivo;
            const b = el("button", {
                className: "evento " + p.estado.toLowerCase(),
                textContent: `${p.formato} · ${objetivo}`,
                title: `#${p.id} · ${p.formato} · ${objetivo} · ${p.estado}`,
            });
            b.addEventListener("click", () => verAnalisisPublicacion(p.id));
            return b;
        });
        celdas.push(el("div", { className: clases.join(" ") },
            el("span", { className: "numero", textContent: dia.getDate() }), ...eventos));
    }
    $("#cal-grilla").replaceChildren(...celdas);
}

function moverMes(delta) {
    mesCalendario = new Date(mesCalendario.getFullYear(), mesCalendario.getMonth() + delta, 1);
    pintarCalendario();
}

$("#cal-negocio").addEventListener("change", pintarCalendario);
$("#cal-anterior").addEventListener("click", () => moverMes(-1));
$("#cal-siguiente").addEventListener("click", () => moverMes(1));
$("#cal-hoy").addEventListener("click", () => { mesCalendario = primerDiaDelMes(new Date()); pintarCalendario(); });

// ---------- Ideas de contenido (RF07) ----------

let productosIdeas = [];

async function abrirIdeas() {
    mostrarVista("#vista-ideas");
    marcarMenu("ideas");
    mostrar("#mensaje-ideas", "");

    let negocios = [], objetivos = [];
    try {
        [negocios, productosIdeas, objetivos] = await Promise.all([api("/negocios"), api("/productos"), api("/objetivos")]);
    } catch (err) {
        mostrar("#mensaje-ideas", err.message, "error");
        return;
    }

    const select = $("#id-negocio");
    const anterior = select.value;
    select.replaceChildren(...negocios.map(n => el("option", { value: n.id, textContent: n.nombre })));
    if (negocios.some(n => String(n.id) === anterior)) select.value = anterior;

    const objetivo = $("#id-objetivo");
    const objetivoAnterior = objetivo.value;
    objetivo.replaceChildren(...objetivos.map(o => el("option", { value: o.valor, textContent: o.descripcion })));
    if (objetivoAnterior) objetivo.value = objetivoAnterior;

    if (negocios.length === 0) {
        $("#id-resultados").replaceChildren();
        mostrar("#mensaje-ideas", "Primero registra un negocio (y, si quieres, sus productos).");
        return;
    }
    pintarProductosIdeas();
    await generarIdeas();
}

// Solo se muestran los productos del negocio elegido
function pintarProductosIdeas() {
    const negocioId = Number($("#id-negocio").value);
    const propios = productosIdeas.filter(p => p.negocioId === negocioId);
    $("#id-producto").replaceChildren(
        el("option", { value: "", textContent: "Todos los productos" }),
        ...propios.map(p => el("option", { value: p.id, textContent: p.nombre })));
}

async function generarIdeas() {
    const params = new URLSearchParams({ objetivo: $("#id-objetivo").value });
    if ($("#id-producto").value) params.set("productoId", $("#id-producto").value);
    try {
        const ideas = await api(`/negocios/${$("#id-negocio").value}/ideas?${params}`);
        mostrar("#mensaje-ideas", "");
        $("#id-resultados").replaceChildren(...ideas.map(tarjetaIdea));
    } catch (err) {
        $("#id-resultados").replaceChildren();
        mostrar("#mensaje-ideas", err.message, "error");
    }
}

function tarjetaIdea(idea) {
    const hashtags = idea.hashtags.join(" ");
    const copiar = el("button", { className: "secundario chico", textContent: "Copiar texto" });
    copiar.addEventListener("click", async () => {
        try {
            await navigator.clipboard.writeText(`${idea.texto}\n\n${hashtags}`);
            copiar.textContent = "Copiado";
        } catch {
            copiar.textContent = "No se pudo copiar";
        }
        setTimeout(() => { copiar.textContent = "Copiar texto"; }, 1500);
    });
    return el("article", { className: "tarjeta idea" },
        el("span", { className: "etiqueta formato", textContent: idea.formato }),
        el("h2", { textContent: idea.titulo }),
        el("p", { textContent: idea.texto }),
        el("p", { className: "hashtags", textContent: hashtags }),
        copiar);
}

$("#id-negocio").addEventListener("change", () => { pintarProductosIdeas(); generarIdeas(); });
$("#id-producto").addEventListener("change", generarIdeas);
$("#id-objetivo").addEventListener("change", generarIdeas);
$("#id-generar").addEventListener("click", generarIdeas);

// Si ya había una sesión abierta en esta pestaña, entra directo al panel
const sesion = usuarioSesion();
if (sesion) entrarAlPanel(sesion);
