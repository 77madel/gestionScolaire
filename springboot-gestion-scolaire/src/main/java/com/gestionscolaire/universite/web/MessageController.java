package com.gestionscolaire.universite.web;

import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.model.CanalMessage;
import com.gestionscolaire.universite.model.StatutMessage;
import com.gestionscolaire.universite.model.TypeMessage;
import com.gestionscolaire.universite.service.AnnonceUniversiteService;
import com.gestionscolaire.universite.service.MessageService;
import com.gestionscolaire.universite.web.MessageDtos.AnnonceSaisieDto;
import com.gestionscolaire.universite.web.MessageDtos.AnnonceUniversiteDto;
import com.gestionscolaire.universite.web.MessageDtos.ApercuAnnonceDto;
import com.gestionscolaire.universite.web.MessageDtos.ApercuDto;
import com.gestionscolaire.universite.web.MessageDtos.MessagesDto;
import com.gestionscolaire.universite.web.MessageDtos.ModeleDto;
import com.gestionscolaire.universite.web.MessageDtos.ModeleSaisieDto;
import com.gestionscolaire.universite.web.MessageDtos.ReglageMessageDto;
import com.gestionscolaire.universite.web.MessageDtos.RenvoiDto;
import com.gestionscolaire.universite.web.MessageDtos.RenvoiResultatDto;
import com.gestionscolaire.universite.web.MessageDtos.ResumeMessagesDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Annonces, messages envoyés et modèles de messages (EF-POR-04 à 08). Les modèles et la limite de SMS sont à la direction. */
@RestController
@RequestMapping("/api/universite")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class MessageController {

    private final MessageService messages;
    private final AnnonceUniversiteService annonces;

    @GetMapping("/messages")
    public MessagesDto lister(@RequestParam(required = false) StatutMessage statut, @RequestParam(required = false) CanalMessage canal, @RequestParam(required = false) TypeMessage type,
                              @RequestParam(required = false) UUID annonce, @RequestParam(required = false) String recherche, @RequestParam(defaultValue = "0") int page) {
        return messages.lister(statut, canal, type, annonce, recherche, page);
    }

    @GetMapping("/messages/resume")
    public ResumeMessagesDto resume() {
        return messages.resume();
    }

    @PostMapping("/messages/renvoi")
    public RenvoiResultatDto renvoyer(@Valid @RequestBody RenvoiDto dto) {
        return messages.renvoyer(dto.ids());
    }

    @GetMapping("/messagerie/modeles")
    public List<ModeleDto> modeles() {
        return messages.modeles();
    }

    @PutMapping("/messagerie/modeles/{type}")
    public ModeleDto enregistrer(@PathVariable TypeMessage type, @Valid @RequestBody ModeleSaisieDto dto) {
        return messages.enregistrer(type, dto);
    }

    @DeleteMapping("/messagerie/modeles/{type}")
    public ModeleDto retablir(@PathVariable TypeMessage type) {
        return messages.retablir(type);
    }

    @PostMapping("/messagerie/modeles/{type}/apercu")
    public ApercuDto apercu(@PathVariable TypeMessage type, @Valid @RequestBody ModeleSaisieDto dto) {
        return messages.apercu(type, dto);
    }

    @GetMapping("/messagerie/reglage")
    public ReglageMessageDto reglage() {
        return messages.lireReglage();
    }

    @PutMapping("/messagerie/reglage")
    public ReglageMessageDto regler(@Valid @RequestBody ReglageMessageDto dto) {
        return messages.regler(dto);
    }

    @GetMapping("/annonces")
    public List<AnnonceUniversiteDto> annonces(@RequestParam UUID annee) {
        return annonces.lister(annee);
    }

    @PostMapping("/annonces")
    @ResponseStatus(HttpStatus.CREATED)
    public AnnonceUniversiteDto publier(@Valid @RequestBody AnnonceSaisieDto dto) {
        return annonces.publier(dto);
    }

    @PostMapping("/annonces/apercu")
    public ApercuAnnonceDto apercuAnnonce(@Valid @RequestBody AnnonceSaisieDto dto) {
        return annonces.apercu(dto);
    }

    @PostMapping("/annonces/{id}/retirer")
    public AnnonceUniversiteDto retirer(@PathVariable UUID id) {
        return annonces.retirer(id);
    }
}
