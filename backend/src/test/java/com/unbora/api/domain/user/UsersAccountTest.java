package com.unbora.api.domain.user;

import com.unbora.api.common.exception.ApiException;
import com.unbora.api.domain.user.dto.GoogleLoginDto;
import com.unbora.api.domain.user.dto.SyncUserDto;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class UsersAccountTest {

    private final UserRepository users = mock(UserRepository.class);
    private final UsersService service = new UsersService(users, null, null, null, null, null, null, null, null, null, null);

    @Test
    void googleSemTokenNaoEntra() {
        assertThrows(ApiException.class,
                () -> service.googleLogin(new GoogleLoginDto(null, "vitima@unbora.test", "X", "1", "web")));
        verifyNoInteractions(users);
    }

    @Test
    void syncDeContaRegistradaExigeASessaoDela() {
        User registered = new User();
        registered.setId("u1");
        registered.setGuest(false);
        when(users.findById("u1")).thenReturn(Optional.of(registered));

        assertThrows(ApiException.class, () -> service.sync(new SyncUserDto("u1", "X", "", false, "web"), null));
        assertThrows(ApiException.class, () -> service.sync(new SyncUserDto("u1", "X", "", false, "web"), "outro"));
        verify(users, never()).save(any());
    }
}
