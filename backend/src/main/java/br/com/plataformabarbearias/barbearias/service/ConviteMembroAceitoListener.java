package br.com.plataformabarbearias.barbearias.service;

import br.com.plataformabarbearias.autenticacao.service.ConviteAceitoEvent;
import br.com.plataformabarbearias.barbearias.repository.BarbeariaRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class ConviteMembroAceitoListener {

    private final BarbeariaRepository barbeariaRepository;

    public ConviteMembroAceitoListener(BarbeariaRepository barbeariaRepository) {
        this.barbeariaRepository = barbeariaRepository;
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void conviteAceito(ConviteAceitoEvent evento) {
        if (evento.barbershopId() == null
                || !("GERENTE".equals(evento.role()) || "BARBEIRO".equals(evento.role()))) {
            return;
        }
        barbeariaRepository.aceitarConviteMembro(evento);
    }
}
