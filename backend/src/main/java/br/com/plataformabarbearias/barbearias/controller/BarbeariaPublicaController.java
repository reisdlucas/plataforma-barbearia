package br.com.plataformabarbearias.barbearias.controller;

import br.com.plataformabarbearias.barbearias.dto.BarbeariaResponse;
import br.com.plataformabarbearias.barbearias.service.BarbeariaService;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public/barbershops")
public class BarbeariaPublicaController {

    private final BarbeariaService barbeariaService;

    public BarbeariaPublicaController(BarbeariaService barbeariaService) {
        this.barbeariaService = barbeariaService;
    }

    @GetMapping("/{barbershopId}")
    public BarbeariaResponse obter(@PathVariable UUID barbershopId) {
        return barbeariaService.obterPublica(barbershopId);
    }
}
