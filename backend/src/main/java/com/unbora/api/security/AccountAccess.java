package com.unbora.api.security;

import com.unbora.api.common.exception.ApiException;
import com.unbora.api.domain.user.User;
import com.unbora.api.domain.user.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * O id de usuario chega pelo cliente e aparece em respostas publicas (o autor de um evento, por exemplo),
 * entao sozinho nao prova nada: os dados de uma conta registrada so abrem com a sessao dela.
 * Convidado nao tem senha; o id aleatorio do aparelho e a unica identificacao que existe.
 */
@Component
public class AccountAccess {

    private final UserRepository users;

    public AccountAccess(UserRepository users) {
        this.users = users;
    }

    public void requireOwner(String userId) {
        if (userId == null || userId.isBlank()) return;
        String id = userId.trim();
        if (id.equals(sessionUserId())) return;
        boolean registered = users.findById(id).map(user -> !isGuest(user)).orElse(false);
        if (registered) throw ApiException.unauthorized("Sessão expirada. Entre novamente.");
    }

    /** Para acoes que so quem entrou na conta pode fazer. */
    public void requireSession(String userId) {
        if (userId == null || !userId.trim().equals(sessionUserId())) {
            throw ApiException.unauthorized("Sessão expirada. Entre novamente.");
        }
    }

    private static boolean isGuest(User user) {
        return Boolean.TRUE.equals(user.getGuest());
    }

    private static String sessionUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof AdminPrincipal principal ? principal.id() : null;
    }
}
