package com.gestionscolaire.controller;

import com.gestionscolaire.dto.MessagesDtos.*;
import com.gestionscolaire.messages.*;
import com.gestionscolaire.model.enums.TypeMessageFamille;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/** Messages et rendez-vous, du côté du parent. */
@RestController
@RequestMapping("/api/espace-eleve")
@RequiredArgsConstructor
@PreAuthorize("hasRole('PARENT')")
public class EspaceParentMessagesController {

    private final HistoriqueMessagesService historique;
    private final RendezVousService rendezVous;

    @GetMapping("/messages")
    public MesMessagesDto messages(@RequestParam(defaultValue = "0") int page) {
        return historique.lesMiens(Math.max(0, page));
    }

    @GetMapping("/messages/voix/{type}")
    public ResponseEntity<byte[]> voix(@PathVariable TypeMessageFamille type) {
        return MessagesEcoleController.son(historique.voix(type));
    }

    @PostMapping("/messages/whatsapp")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void whatsapp(@Valid @RequestBody AccordWhatsappDto dto) {
        historique.whatsapp(dto.accepte());
    }

    @GetMapping("/rendez-vous")
    public List<RendezVousDto> rendezVous() {
        return rendezVous.lesMiens();
    }

    @PostMapping("/rendez-vous")
    public RendezVousDto demander(@Valid @RequestBody DemandeRendezVousDto dto) {
        return rendezVous.demander(dto);
    }

    @PostMapping("/rendez-vous/{id}/reponse")
    public RendezVousDto repondre(@PathVariable UUID id, @Valid @RequestBody ReponseRendezVousDto dto) {
        return rendezVous.repondre(id, dto);
    }
}
