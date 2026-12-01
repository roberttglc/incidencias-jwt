package com.example.incidenciasjwt.security;

import com.example.incidenciasjwt.model.Rol;
import com.example.incidenciasjwt.model.Usuario;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

@Getter
public class UsuarioPrincipal implements UserDetails {

    private final Long id;
    private final String username;
    private final String nombre;
    private final String password;
    private final Rol rol;
    private final Collection<? extends GrantedAuthority> authorities;

    public UsuarioPrincipal(Usuario usuario) {
        this.id = usuario.getId();
        this.username = usuario.getUsername();
        this.nombre = usuario.getNombre();
        this.password = usuario.getPassword();
        this.rol = usuario.getRol();
        this.authorities = List.of(new SimpleGrantedAuthority(usuario.getRol().name()));
    }

    public UsuarioPrincipal(Long id, String username, String nombre, Rol rol) {
        this.id = id;
        this.username = username;
        this.nombre = nombre;
        this.password = "";
        this.rol = rol;
        this.authorities = List.of(new SimpleGrantedAuthority(rol.name()));
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return username;
    }
}
