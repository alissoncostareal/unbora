package com.unbora.api.security;

import com.unbora.api.common.exception.ApiException;
import com.unbora.api.domain.user.User;
import com.unbora.api.domain.user.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AccountAccessTest {

    private final UserRepository users = mock(UserRepository.class);
    private final AccountAccess access = new AccountAccess(users);

    @BeforeEach
    void accounts() {
        SecurityContextHolder.clearContext();
        when(users.findById("ana")).thenReturn(Optional.of(user(false)));
        when(users.findById("convidado")).thenReturn(Optional.of(user(true)));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void contaRegistradaSoAbreComASessaoDela() {
        assertThrows(ApiException.class, () -> access.requireOwner("ana"));
        signIn("bia");
        assertThrows(ApiException.class, () -> access.requireOwner("ana"));
        signIn("ana");
        assertDoesNotThrow(() -> access.requireOwner(" ana "));
    }

    @Test
    void convidadoContinuaSemSenha() {
        assertDoesNotThrow(() -> access.requireOwner("convidado"));
        assertDoesNotThrow(() -> access.requireOwner("aparelho-novo"));
        assertDoesNotThrow(() -> access.requireOwner(null));
    }

    @Test
    void criarEmNomeDeOutroExigeSessao() {
        assertThrows(ApiException.class, () -> access.requireSession("convidado"));
        signIn("ana");
        assertDoesNotThrow(() -> access.requireSession("ana"));
        assertThrows(ApiException.class, () -> access.requireSession("bia"));
    }

    private static void signIn(String id) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                new AdminPrincipal(id, "", "", "USER"), null, List.of()));
    }

    private static User user(boolean guest) {
        User user = new User();
        user.setGuest(guest);
        return user;
    }
}
