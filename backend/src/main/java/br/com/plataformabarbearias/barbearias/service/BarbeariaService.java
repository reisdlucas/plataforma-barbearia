package br.com.plataformabarbearias.barbearias.service;

import br.com.plataformabarbearias.autenticacao.dto.ConviteResponse;
import br.com.plataformabarbearias.autenticacao.entity.ContaAutenticada;
import br.com.plataformabarbearias.autenticacao.repository.UsuarioAutenticacaoRepository.Convite;
import br.com.plataformabarbearias.autenticacao.service.AutenticacaoService;
import br.com.plataformabarbearias.barbearias.dto.AtualizarBarbeariaRequest;
import br.com.plataformabarbearias.barbearias.dto.AtualizarPerfilBarbeiroRequest;
import br.com.plataformabarbearias.barbearias.dto.BarbeiroResponse;
import br.com.plataformabarbearias.barbearias.dto.BarbeariaPageResponse;
import br.com.plataformabarbearias.barbearias.dto.BarbeariaResponse;
import br.com.plataformabarbearias.barbearias.dto.CadastroBarbeariaResponse;
import br.com.plataformabarbearias.barbearias.dto.ConviteMembroResponse;
import br.com.plataformabarbearias.barbearias.dto.CriarBarbeiroRequest;
import br.com.plataformabarbearias.barbearias.dto.CriarBarbeariaRequest;
import br.com.plataformabarbearias.barbearias.entity.Barbeiro;
import br.com.plataformabarbearias.barbearias.entity.Barbearia;
import br.com.plataformabarbearias.barbearias.repository.BarbeariaRepository;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class BarbeariaService {

    private static final int TAMANHO_MAXIMO_PAGINA = 100;

    private final BarbeariaRepository barbeariaRepository;
    private final AutenticacaoService autenticacaoService;
    private final CpfProtector cpfProtector;

    public BarbeariaService(BarbeariaRepository barbeariaRepository,
            AutenticacaoService autenticacaoService, CpfProtector cpfProtector) {
        this.barbeariaRepository = barbeariaRepository;
        this.autenticacaoService = autenticacaoService;
        this.cpfProtector = cpfProtector;
    }

    @Transactional
    public CadastroBarbeariaResponse cadastrar(CriarBarbeariaRequest request, ContaAutenticada ator) {
        exigirAdministradorGlobal(ator);
        CpfProtector.CpfProtegido cpf = cpfProtector.proteger(request.gerente().cpf());
        exigirCpfDisponivel(cpf.fingerprint());
        Barbearia barbearia = new Barbearia(UUID.randomUUID(), request.nome().trim(), normalizarCnpj(request.cnpj()),
                normalizarTelefone(request.telefone()), normalizarOpcional(request.email()),
                normalizarCep(request.cep()),
                request.logradouro().trim(), request.numero().trim(), normalizarOpcional(request.complemento()),
                request.bairro().trim(), request.cidade().trim(), normalizarUf(request.uf()),
                normalizarFusoHorario(request.fusoHorario()), null, null, null, null, null, "PENDING", ator.id());
        try {
            barbeariaRepository.criar(barbearia);
        } catch (DuplicateKeyException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Já existe uma barbearia com os dados informados");
        }
        return criarConviteGerente(barbearia, request.gerente(), cpf, ator);
    }

    @Transactional(readOnly = true)
    public BarbeariaPageResponse listar(int pagina, int tamanho, ContaAutenticada ator) {
        exigirAdministradorGlobal(ator);
        if (pagina < 0 || tamanho < 1 || tamanho > TAMANHO_MAXIMO_PAGINA) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Parâmetros de paginação inválidos");
        }
        long deslocamento = (long) pagina * tamanho;
        if (deslocamento > Integer.MAX_VALUE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Parâmetros de paginação inválidos");
        }
        List<BarbeariaResponse> itens = barbeariaRepository.listar(tamanho, (int) deslocamento).stream()
                .map(Barbearia::toResponse).toList();
        return new BarbeariaPageResponse(itens, pagina, tamanho, barbeariaRepository.contar());
    }

    @Transactional(readOnly = true)
    public BarbeariaResponse obter(UUID barbershopId, ContaAutenticada ator) {
        Barbearia barbearia = exigirBarbearia(barbershopId);
        exigirAcesso(ator, barbearia);
        return barbearia.toResponse();
    }

    @Transactional(readOnly = true)
    public BarbeariaResponse obterPublica(UUID barbershopId) {
        return barbeariaRepository.buscarPublica(barbershopId).map(Barbearia::toResponse)
                .orElseThrow(() -> naoEncontrada("Barbearia não encontrada"));
    }

    @Transactional
    public BarbeariaResponse atualizar(UUID barbershopId, AtualizarBarbeariaRequest request, ContaAutenticada ator) {
        Barbearia atual = exigirBarbearia(barbershopId);
        exigirAcesso(ator, atual);
        Barbearia atualizada = new Barbearia(atual.id(), request.nome().trim(), normalizarCnpj(request.cnpj()),
                normalizarTelefone(request.telefone()), normalizarOpcional(request.email()),
                normalizarCep(request.cep()),
                request.logradouro().trim(), request.numero().trim(), normalizarOpcional(request.complemento()),
                request.bairro().trim(), request.cidade().trim(), normalizarUf(request.uf()),
                normalizarFusoHorario(request.fusoHorario()), normalizarOpcional(request.descricaoPublica()),
                normalizarTelefoneOpcional(request.whatsapp()), normalizarUrl(request.site()),
                normalizarUrl(request.instagram()), normalizarUrl(request.facebook()),
                atual.status(), atual.criadoPor());
        try {
            barbeariaRepository.atualizar(atualizada);
        } catch (DuplicateKeyException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Já existe uma barbearia com o CNPJ informado");
        }
        return atualizada.toResponse();
    }

    @Transactional
    public void alterarStatus(UUID barbershopId, String status, ContaAutenticada ator) {
        exigirAdministradorGlobal(ator);
        exigirBarbearia(barbershopId);
        barbeariaRepository.alterarStatus(barbershopId, status);
    }

    @Transactional
    public ConviteMembroResponse substituirGerente(UUID barbershopId,
            CriarBarbeariaRequest.GerenteRequest gerente, ContaAutenticada ator) {
        exigirAdministradorGlobal(ator);
        Barbearia barbearia = exigirBarbearia(barbershopId);
        if (!"ACTIVE".equals(barbearia.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Somente uma barbearia ativa pode substituir o gerente responsável");
        }
        CpfProtector.CpfProtegido cpf = cpfProtector.proteger(gerente.cpf());
        exigirCpfDisponivel(cpf.fingerprint());
        return ConviteMembroResponse.de(criarConvite(gerente.email(), "GERENTE", barbearia.id(),
                gerente.nome(), gerente.telefone(), cpf, ator));
    }

    @Transactional
    public ConviteMembroResponse convidarBarbeiro(UUID barbershopId,
            CriarBarbeiroRequest request, ContaAutenticada ator) {
        Barbearia barbearia = exigirBarbearia(barbershopId);
        exigirAcesso(ator, barbearia);
        exigirBarbeariaAtiva(barbearia);
        Convite convite = criarConvite(request.email(), "BARBEIRO", barbershopId, request.nome(),
                request.telefone(), null, ator);
        return ConviteMembroResponse.de(convite);
    }

    @Transactional(readOnly = true)
    public List<BarbeiroResponse> listarBarbeiros(UUID barbershopId, boolean incluirInativos, ContaAutenticada ator) {
        Barbearia barbearia = exigirBarbearia(barbershopId);
        exigirAcesso(ator, barbearia);
        return barbeariaRepository.listarBarbeiros(barbershopId, incluirInativos).stream()
                .map(Barbeiro::toResponse).toList();
    }

    @Transactional
    public BarbeiroResponse atualizarBarbeiro(UUID barbershopId, UUID professionalId,
            AtualizarPerfilBarbeiroRequest request, ContaAutenticada ator) {
        Barbearia barbearia = exigirBarbearia(barbershopId);
        exigirAcesso(ator, barbearia);
        int atualizados = barbeariaRepository.atualizarPerfilBarbeiro(barbershopId, professionalId,
                request.nomePublico().trim(), normalizarOpcional(request.biografia()),
                normalizarUrl(request.fotoUrl()));
        if (atualizados != 1) {
            throw naoEncontrada("Barbeiro não encontrado");
        }
        return barbeariaRepository.buscarBarbeiro(barbershopId, professionalId).orElseThrow()
                .toResponse();
    }

    @Transactional
    public void alterarStatusBarbeiro(UUID barbershopId, UUID professionalId,
            boolean ativo, ContaAutenticada ator) {
        Barbearia barbearia = exigirBarbearia(barbershopId);
        exigirAcesso(ator, barbearia);
        try {
            if (barbeariaRepository.alterarStatusBarbeiro(barbershopId, professionalId, ator.id(), ativo) != 1) {
                throw naoEncontrada("Barbeiro não encontrado");
            }
        } catch (DuplicateKeyException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "O barbeiro já possui um vínculo ativo com outra barbearia");
        }
    }

    private CadastroBarbeariaResponse criarConviteGerente(Barbearia barbearia,
            CriarBarbeariaRequest.GerenteRequest gerente, CpfProtector.CpfProtegido cpf, ContaAutenticada ator) {
        Convite convite = criarConvite(gerente.email(), "GERENTE", barbearia.id(), gerente.nome(),
                gerente.telefone(), cpf, ator);
        return new CadastroBarbeariaResponse(barbearia.toResponse(), ConviteResponse.de(convite));
    }

    private Convite criarConvite(String email, String role, UUID barbershopId, String name,
            String phone, CpfProtector.CpfProtegido cpf, ContaAutenticada ator) {
        String emailNormalizado = email.trim().toLowerCase(Locale.ROOT);
        try {
            Convite convite = autenticacaoService.criarConvite(emailNormalizado, role, barbershopId, ator.id());
            barbeariaRepository.criarConviteMembro(convite.id(), barbershopId, role, name.trim(),
                    normalizarTelefone(phone), cpf);
            return convite;
        } catch (DuplicateKeyException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Já existe um convite ativo ou um vínculo com os dados informados");
        }
    }

    private void exigirCpfDisponivel(String fingerprint) {
        if (barbeariaRepository.cpfEmUso(fingerprint)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "O CPF informado já está associado a um gerente ou convite ativo");
        }
    }

    private Barbearia exigirBarbearia(UUID id) {
        return barbeariaRepository.buscar(id).orElseThrow(() -> naoEncontrada("Barbearia não encontrada"));
    }

    private void exigirAcesso(ContaAutenticada ator, Barbearia barbearia) {
        if (ator.papeis().contains("ADMIN_GLOBAL")) {
            return;
        }
        if (!ator.papeis().contains("GERENTE")
                || !barbeariaRepository.gerenteVinculado(barbearia.id(), ator.id())) {
            throw naoEncontrada("Barbearia não encontrada");
        }
    }

    private void exigirAdministradorGlobal(ContaAutenticada ator) {
        if (!ator.papeis().contains("ADMIN_GLOBAL")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Somente um administrador global pode executar esta operação");
        }
    }

    private void exigirBarbeariaAtiva(Barbearia barbearia) {
        if (!"ACTIVE".equals(barbearia.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A operação exige uma barbearia ativa");
        }
    }

    private String normalizarCnpj(String cnpj) {
        String normalizado = normalizarOpcional(cnpj);
        if (normalizado == null) {
            return null;
        }
        String digitos = normalizado.replaceAll("[^0-9]", "");
        if (digitos.length() != 14) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CNPJ inválido");
        }
        return digitos;
    }

    private String normalizarCep(String cep) {
        String digitos = cep.replaceAll("[^0-9]", "");
        if (digitos.length() != 8) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CEP inválido");
        }
        return digitos;
    }

    private String normalizarUf(String uf) {
        return uf.trim().toUpperCase(Locale.ROOT);
    }

    private String normalizarFusoHorario(String fusoHorario) {
        try {
            return ZoneId.of(fusoHorario.trim()).getId();
        } catch (DateTimeException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Fuso horário inválido");
        }
    }

    private String normalizarTelefone(String telefone) {
        return telefone.replaceAll("[^0-9+]", "");
    }

    private String normalizarTelefoneOpcional(String telefone) {
        String normalizado = normalizarOpcional(telefone);
        return normalizado == null ? null : normalizarTelefone(normalizado);
    }

    private String normalizarUrl(String url) {
        String normalizada = normalizarOpcional(url);
        if (normalizada != null && !normalizada.startsWith("https://")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "URLs públicas devem usar HTTPS");
        }
        return normalizada;
    }

    private String normalizarOpcional(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    private ResponseStatusException naoEncontrada(String mensagem) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, mensagem);
    }
}
