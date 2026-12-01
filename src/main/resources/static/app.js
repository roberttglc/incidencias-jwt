const API_URL = "/api";

const alerta = document.getElementById("alerta");
const seccionAuth = document.getElementById("seccion-auth");
const seccionApp = document.getElementById("seccion-app");
const sesionInfo = document.getElementById("sesion-info");
const usuarioActualSpan = document.getElementById("usuario-actual");
const panelAdmin = document.getElementById("panel-admin");
const listaIncidencias = document.getElementById("lista-incidencias");
const detalleIncidencia = document.getElementById("detalle-incidencia");
const tablaUsuarios = document.getElementById("tabla-usuarios");

function obtenerSesion() {
    const token = localStorage.getItem("jwt_token");
    const usuario = localStorage.getItem("jwt_usuario");
    if (!token || !usuario) return null;
    try {
        return { token, usuario: JSON.parse(usuario) };
    } catch {
        return null;
    }
}

function guardarSesion(data) {
    localStorage.setItem("jwt_token", data.token);
    localStorage.setItem("jwt_usuario", JSON.stringify({
        id: data.id,
        username: data.username,
        nombre: data.nombre,
        rol: data.rol
    }));
}

function cerrarSesion() {
    localStorage.removeItem("jwt_token");
    localStorage.removeItem("jwt_usuario");
    detalleIncidencia.classList.add("hidden");
    actualizarVista();
}

function mostrarMensaje(texto, tipo = "ok") {
    alerta.textContent = texto;
    alerta.className = `alerta ${tipo === "error" ? "alerta-error" : "alerta-ok"}`;
}

function limpiarMensaje() {
    alerta.className = "alerta hidden";
    alerta.textContent = "";
}

async function peticionApi(ruta, opciones = {}) {
    const sesion = obtenerSesion();
    const headers = {
        "Content-Type": "application/json",
        ...(opciones.headers || {})
    };

    if (sesion && sesion.token) {
        headers["Authorization"] = `Bearer ${sesion.token}`;
    }

    const respuesta = await fetch(`${API_URL}${ruta}`, {
        ...opciones,
        headers
    });

    if (respuesta.status === 204) {
        return null;
    }

    let datos = null;
    try {
        datos = await respuesta.json();
    } catch {
        datos = null;
    }

    if (!respuesta.ok) {
        const mensaje = (datos && datos.mensaje) ? datos.mensaje : `Error HTTP ${respuesta.status}`;
        if (respuesta.status === 401 && sesion) {
            mostrarMensaje(`Sesión no válida (401): ${mensaje}`, "error");
        }
        throw new Error(`${respuesta.status}: ${mensaje}`);
    }

    return datos;
}

function actualizarVista() {
    const sesion = obtenerSesion();
    if (!sesion) {
        seccionAuth.classList.remove("hidden");
        seccionApp.classList.add("hidden");
        sesionInfo.classList.add("hidden");
        panelAdmin.classList.add("hidden");
        return;
    }

    const { usuario } = sesion;
    seccionAuth.classList.add("hidden");
    seccionApp.classList.remove("hidden");
    sesionInfo.classList.remove("hidden");
    usuarioActualSpan.textContent = `${usuario.nombre} (${usuario.username} - ${usuario.rol})`;

    cargarIncidencias();

    if (usuario.rol === "ROLE_ADMIN") {
        panelAdmin.classList.remove("hidden");
        cargarUsuarios();
    } else {
        panelAdmin.classList.add("hidden");
    }
}

async function cargarIncidencias() {
    const sesion = obtenerSesion();
    if (!sesion) return;

    try {
        const incidencias = await peticionApi("/incidencias");
        renderizarIncidencias(incidencias, sesion.usuario.rol);
    } catch (err) {
        mostrarMensaje(err.message, "error");
    }
}

function renderizarIncidencias(incidencias, rol) {
    listaIncidencias.innerHTML = "";
    if (!incidencias || incidencias.length === 0) {
        listaIncidencias.innerHTML = "<p>No hay incidencias para mostrar.</p>";
        return;
    }

    const puedeCambiarEstado = rol === "ROLE_TECNICO" || rol === "ROLE_ADMIN";
    const puedeEliminar = rol === "ROLE_ADMIN";

    incidencias.forEach(inc => {
        const div = document.createElement("div");
        div.className = "incidencia-item";

        const fecha = new Date(inc.fechaCreacion).toLocaleString("es-ES");

        div.innerHTML = `
            <div class="incidencia-cabecera">
                <strong>#${inc.id} - ${escaparHtml(inc.titulo)}</strong>
                <span class="estado estado-${inc.estado}">${inc.estado}</span>
            </div>
            <div class="incidencia-meta">
                Autor: ${escaparHtml(inc.autorNombre)} (${escaparHtml(inc.autorUsername)}) | Fecha: ${fecha}
            </div>
            <p>${escaparHtml(inc.descripcion)}</p>
        `;

        if (puedeCambiarEstado || puedeEliminar) {
            const acciones = document.createElement("div");
            acciones.className = "incidencia-acciones";

            if (puedeCambiarEstado) {
                const select = document.createElement("select");
                ["ABIERTA", "EN_PROCESO", "RESUELTA"].forEach(est => {
                    const opt = document.createElement("option");
                    opt.value = est;
                    opt.textContent = est;
                    if (est === inc.estado) opt.selected = true;
                    select.appendChild(opt);
                });

                const btnEstado = document.createElement("button");
                btnEstado.type = "button";
                btnEstado.textContent = "Actualizar estado";
                btnEstado.addEventListener("click", () => cambiarEstadoIncidencia(inc.id, select.value));

                acciones.appendChild(select);
                acciones.appendChild(btnEstado);
            }

            if (puedeEliminar) {
                const btnEliminar = document.createElement("button");
                btnEliminar.type = "button";
                btnEliminar.className = "btn-peligro";
                btnEliminar.textContent = "Eliminar";
                btnEliminar.addEventListener("click", () => eliminarIncidencia(inc.id));
                acciones.appendChild(btnEliminar);
            }

            div.appendChild(acciones);
        }

        listaIncidencias.appendChild(div);
    });
}

async function cambiarEstadoIncidencia(id, nuevoEstado) {
    limpiarMensaje();
    try {
        await peticionApi(`/incidencias/${id}/estado`, {
            method: "PATCH",
            body: JSON.stringify({ estado: nuevoEstado })
        });
        mostrarMensaje(`Incidencia #${id} actualizada a ${nuevoEstado}`);
        cargarIncidencias();
    } catch (err) {
        mostrarMensaje(err.message, "error");
    }
}

async function eliminarIncidencia(id) {
    limpiarMensaje();
    try {
        await peticionApi(`/incidencias/${id}`, { method: "DELETE" });
        mostrarMensaje(`Incidencia #${id} eliminada`);
        cargarIncidencias();
    } catch (err) {
        mostrarMensaje(err.message, "error");
    }
}

async function cargarUsuarios() {
    try {
        const usuarios = await peticionApi("/usuarios");
        tablaUsuarios.innerHTML = "";

        usuarios.forEach(u => {
            const tr = document.createElement("tr");
            tr.innerHTML = `
                <td>${u.id}</td>
                <td>${escaparHtml(u.username)}</td>
                <td>${escaparHtml(u.nombre)}</td>
                <td>${u.rol}</td>
            `;

            const tdAcciones = document.createElement("td");
            tdAcciones.className = "acciones-rol";

            const select = document.createElement("select");
            ["ROLE_USER", "ROLE_TECNICO", "ROLE_ADMIN"].forEach(r => {
                const opt = document.createElement("option");
                opt.value = r;
                opt.textContent = r;
                if (r === u.rol) opt.selected = true;
                select.appendChild(opt);
            });

            const btn = document.createElement("button");
            btn.type = "button";
            btn.textContent = "Guardar";
            btn.addEventListener("click", () => cambiarRolUsuario(u.id, select.value));

            tdAcciones.appendChild(select);
            tdAcciones.appendChild(btn);
            tr.appendChild(tdAcciones);
            tablaUsuarios.appendChild(tr);
        });
    } catch (err) {
        mostrarMensaje(err.message, "error");
    }
}

async function cambiarRolUsuario(id, nuevoRol) {
    limpiarMensaje();
    try {
        const actualizado = await peticionApi(`/usuarios/${id}/rol`, {
            method: "PATCH",
            body: JSON.stringify({ rol: nuevoRol })
        });
        mostrarMensaje(`Rol de ${actualizado.username} cambiado a ${actualizado.rol}`);
        cargarUsuarios();
    } catch (err) {
        mostrarMensaje(err.message, "error");
    }
}

function escaparHtml(texto) {
    const div = document.createElement("div");
    div.textContent = texto ?? "";
    return div.innerHTML;
}

document.getElementById("form-login").addEventListener("submit", async (e) => {
    e.preventDefault();
    limpiarMensaje();
    const username = document.getElementById("login-username").value.trim();
    const password = document.getElementById("login-password").value;

    try {
        const data = await peticionApi("/auth/login", {
            method: "POST",
            body: JSON.stringify({ username, password })
        });
        guardarSesion(data);
        e.target.reset();
        mostrarMensaje(`Sesión iniciada como ${data.username}`);
        actualizarVista();
    } catch (err) {
        mostrarMensaje(err.message, "error");
    }
});

document.getElementById("form-registro").addEventListener("submit", async (e) => {
    e.preventDefault();
    limpiarMensaje();
    const username = document.getElementById("reg-username").value.trim();
    const nombre = document.getElementById("reg-nombre").value.trim();
    const password = document.getElementById("reg-password").value;

    try {
        const data = await peticionApi("/auth/registro", {
            method: "POST",
            body: JSON.stringify({ username, nombre, password })
        });
        e.target.reset();
        mostrarMensaje(`Usuario ${data.username} registrado con rol ${data.rol}. Ya puedes iniciar sesión.`);
    } catch (err) {
        mostrarMensaje(err.message, "error");
    }
});

document.getElementById("form-incidencia").addEventListener("submit", async (e) => {
    e.preventDefault();
    limpiarMensaje();
    const titulo = document.getElementById("inc-titulo").value.trim();
    const descripcion = document.getElementById("inc-descripcion").value.trim();

    try {
        const creada = await peticionApi("/incidencias", {
            method: "POST",
            body: JSON.stringify({ titulo, descripcion })
        });
        e.target.reset();
        mostrarMensaje(`Incidencia #${creada.id} registrada correctamente`);
        cargarIncidencias();
    } catch (err) {
        mostrarMensaje(err.message, "error");
    }
});

document.getElementById("form-buscar-id").addEventListener("submit", async (e) => {
    e.preventDefault();
    limpiarMensaje();
    const id = document.getElementById("buscar-id-input").value;
    if (!id) return;

    try {
        const inc = await peticionApi(`/incidencias/${id}`);
        detalleIncidencia.innerHTML = `
            <strong>Incidencia #${inc.id}: ${escaparHtml(inc.titulo)}</strong> (${inc.estado})<br>
            <span>Autor: ${escaparHtml(inc.autorNombre)} (${escaparHtml(inc.autorUsername)})</span><br>
            <p>${escaparHtml(inc.descripcion)}</p>
        `;
        detalleIncidencia.classList.remove("hidden");
    } catch (err) {
        detalleIncidencia.classList.add("hidden");
        mostrarMensaje(err.message, "error");
    }
});

document.getElementById("btn-logout").addEventListener("click", () => {
    limpiarMensaje();
    cerrarSesion();
});

document.getElementById("btn-recargar-incidencias").addEventListener("click", cargarIncidencias);
document.getElementById("btn-recargar-usuarios").addEventListener("click", cargarUsuarios);

actualizarVista();
