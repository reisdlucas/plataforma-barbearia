package br.com.plataformabarbearias.autenticacao.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ContaAutenticadaTest {

    @Test
    void deveExporIdentidadeEAutoridadesDaContaAtiva() {
        ContaAutenticada conta = conta("ACTIVE", null, false, List.of("CLIENTE", "BARBEIRO"));

        assertThat(conta.getUsername()).isEqualTo(conta.email());
        assertThat(conta.getPassword()).isEqualTo(conta.senhaHash());
        assertThat(conta.getAuthorities()).extracting("authority")
                .containsExactlyInAnyOrder("ROLE_CLIENTE", "ROLE_BARBEIRO");
        assertThat(conta.isEnabled()).isTrue();
        assertThat(conta.isAccountNonExpired()).isTrue();
        assertThat(conta.isCredentialsNonExpired()).isTrue();
    }

    @Test
    void senhaExpiradaDeveRestringirAutoridadesAoFluxoDeTroca() {
        ContaAutenticada conta = conta("ACTIVE", null, true, List.of("ADMIN_GLOBAL"));

        assertThat(conta.getAuthorities()).extracting("authority")
                .containsExactly("ROLE_PASSWORD_CHANGE_REQUIRED");
    }

    @Test
    void contaDesativadaOuBloqueadaDeveSerIdentificadaCorretamente() {
        ContaAutenticada desativada = conta("DISABLED", null, false, List.of("CLIENTE"));
        ContaAutenticada bloqueada = conta("ACTIVE", Instant.now().plusSeconds(60), false, List.of("CLIENTE"));
        ContaAutenticada desbloqueada = conta("ACTIVE", Instant.now().minusSeconds(60), false, List.of("CLIENTE"));

        assertThat(desativada.isEnabled()).isFalse();
        assertThat(bloqueada.isAccountNonLocked()).isFalse();
        assertThat(desbloqueada.isAccountNonLocked()).isTrue();
        assertThat(conta("ACTIVE", null, false, List.of()).isAccountNonLocked()).isTrue();
    }

    private ContaAutenticada conta(String status, Instant bloqueadaAte, boolean senhaExpirada, List<String> papeis) {
        return new ContaAutenticada(UUID.randomUUID(), "Conta de teste", "qa@example.invalid", "hash", status,
                bloqueadaAte, papeis, senhaExpirada);
    }
}
