package br.com.plataformabarbearias.barbearias.controller;

import br.com.plataformabarbearias.autenticacao.entity.ContaAutenticada;
import br.com.plataformabarbearias.barbearias.dto.AlterarStatusRequest;
import br.com.plataformabarbearias.barbearias.dto.AtualizarBarbeariaRequest;
import br.com.plataformabarbearias.barbearias.dto.AtualizarPerfilBarbeiroRequest;
import br.com.plataformabarbearias.barbearias.dto.BarbeiroResponse;
import br.com.plataformabarbearias.barbearias.dto.BarbeariaPageResponse;
import br.com.plataformabarbearias.barbearias.dto.BarbeariaResponse;
import br.com.plataformabarbearias.barbearias.dto.CadastroBarbeariaResponse;
import br.com.plataformabarbearias.barbearias.dto.ConviteMembroResponse;
import br.com.plataformabarbearias.barbearias.dto.CriarBarbeiroRequest;
import br.com.plataformabarbearias.barbearias.dto.CriarBarbeariaRequest;
import br.com.plataformabarbearias.barbearias.service.BarbeariaService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/barbershops")
public class BarbeariaController {

    private final BarbeariaService barbeariaService;

    public BarbeariaController(BarbeariaService barbeariaService) {
        this.barbeariaService = barbeariaService;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN_GLOBAL')")
    public ResponseEntity<CadastroBarbeariaResponse> cadastrar(@Valid @RequestBody CriarBarbeariaRequest request,
            @AuthenticationPrincipal ContaAutenticada ator) {
        CadastroBarbeariaResponse resposta = barbeariaService.cadastrar(request, ator);
        return ResponseEntity.created(URI.create("/api/v1/barbershops/" + resposta.barbearia().id()))
                .body(resposta);
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN_GLOBAL')")
    public BarbeariaPageResponse listar(@RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamanho, @AuthenticationPrincipal ContaAutenticada ator) {
        return barbeariaService.listar(pagina, tamanho, ator);
    }

    @GetMapping("/{barbershopId}")
    @PreAuthorize("hasAnyRole('ADMIN_GLOBAL', 'GERENTE')")
    public BarbeariaResponse obter(@PathVariable UUID barbershopId,
            @AuthenticationPrincipal ContaAutenticada ator) {
        return barbeariaService.obter(barbershopId, ator);
    }

    @PutMapping("/{barbershopId}")
    @PreAuthorize("hasAnyRole('ADMIN_GLOBAL', 'GERENTE')")
    public BarbeariaResponse atualizar(@PathVariable UUID barbershopId,
            @Valid @RequestBody AtualizarBarbeariaRequest request,
            @AuthenticationPrincipal ContaAutenticada ator) {
        return barbeariaService.atualizar(barbershopId, request, ator);
    }

    @PatchMapping("/{barbershopId}/status")
    @PreAuthorize("hasRole('ADMIN_GLOBAL')")
    public ResponseEntity<Void> alterarStatus(@PathVariable UUID barbershopId,
            @Valid @RequestBody AlterarStatusRequest request,
            @AuthenticationPrincipal ContaAutenticada ator) {
        barbeariaService.alterarStatus(barbershopId, request.status(), ator);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{barbershopId}/manager-invitations")
    @PreAuthorize("hasRole('ADMIN_GLOBAL')")
    public ResponseEntity<ConviteMembroResponse> substituirGerente(@PathVariable UUID barbershopId,
            @Valid @RequestBody CriarBarbeariaRequest.GerenteRequest gerente,
            @AuthenticationPrincipal ContaAutenticada ator) {
        ConviteMembroResponse resposta = barbeariaService.substituirGerente(barbershopId, gerente, ator);
        return ResponseEntity.status(201).body(resposta);
    }

    @PostMapping("/{barbershopId}/barbers")
    @PreAuthorize("hasAnyRole('ADMIN_GLOBAL', 'GERENTE')")
    public ResponseEntity<ConviteMembroResponse> convidarBarbeiro(@PathVariable UUID barbershopId,
            @Valid @RequestBody CriarBarbeiroRequest request,
            @AuthenticationPrincipal ContaAutenticada ator) {
        ConviteMembroResponse resposta = barbeariaService.convidarBarbeiro(barbershopId, request, ator);
        return ResponseEntity.accepted().body(resposta);
    }

    @GetMapping("/{barbershopId}/barbers")
    @PreAuthorize("hasAnyRole('ADMIN_GLOBAL', 'GERENTE')")
    public List<BarbeiroResponse> listarBarbeiros(@PathVariable UUID barbershopId,
            @RequestParam(defaultValue = "false") boolean incluirInativos,
            @AuthenticationPrincipal ContaAutenticada ator) {
        return barbeariaService.listarBarbeiros(barbershopId, incluirInativos, ator);
    }

    @PutMapping("/{barbershopId}/barbers/{professionalId}")
    @PreAuthorize("hasAnyRole('ADMIN_GLOBAL', 'GERENTE')")
    public BarbeiroResponse atualizarBarbeiro(@PathVariable UUID barbershopId,
            @PathVariable UUID professionalId, @Valid @RequestBody AtualizarPerfilBarbeiroRequest request,
            @AuthenticationPrincipal ContaAutenticada ator) {
        return barbeariaService.atualizarBarbeiro(barbershopId, professionalId, request, ator);
    }

    @PatchMapping("/{barbershopId}/barbers/{professionalId}/status")
    @PreAuthorize("hasAnyRole('ADMIN_GLOBAL', 'GERENTE')")
    public ResponseEntity<Void> alterarStatusBarbeiro(@PathVariable UUID barbershopId,
            @PathVariable UUID professionalId, @Valid @RequestBody AlterarStatusRequest request,
            @AuthenticationPrincipal ContaAutenticada ator) {
        barbeariaService.alterarStatusBarbeiro(barbershopId, professionalId,
                "ACTIVE".equals(request.status()), ator);
        return ResponseEntity.noContent().build();
    }
}
