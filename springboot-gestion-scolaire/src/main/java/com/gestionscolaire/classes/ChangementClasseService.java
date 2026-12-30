package com.gestionscolaire.classes;

import com.gestionscolaire.dto.ClassesDtos.ChangementDto;
import com.gestionscolaire.dto.ClassesDtos.ChangementSaisieDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.ChangementClasse;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.Tuteur;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.repository.ChangementClasseRepository;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.TuteurRepository;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.service.NotificationInterneService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Un élève change de classe en cours d'année ; ses notes le suivent et le passage reste écrit (CLS-03). */
@Service
@RequiredArgsConstructor
@Transactional
public class ChangementClasseService {

    private final ChangementClasseRepository repository;
    private final InscriptionRepository inscriptionRepository;
    private final ClasseRepository classeRepository;
    private final TuteurRepository tuteurRepository;
    private final EffectifsService effectifs;
    private final NotificationInterneService notifications;
    private final AuteurCourant auteur;

    public List<ChangementDto> changer(UUID inscriptionId, ChangementSaisieDto dto) {
        Inscription inscription = inscriptionRepository.findById(inscriptionId).orElseThrow(() -> new ResourceNotFoundException("Inscription", inscriptionId));
        Classe nouvelle = classeRepository.findById(dto.classeId()).orElseThrow(() -> new ResourceNotFoundException("Classe", dto.classeId()));
        if (inscription.getEleve().getStatutScolarite() == StatutScolarite.SORTI) {
            throw new RegleGestionException("Cet élève a quitté l'école.");
        }
        if (nouvelle.getId().equals(inscription.getClasse().getId())) {
            throw new RegleGestionException("L'élève est déjà dans cette classe.");
        }
        if (!nouvelle.getAnneeScolaire().getId().equals(inscription.getAnneeScolaire().getId())) {
            throw new RegleGestionException("Cette classe n'est pas de la même année scolaire.");
        }
        if (inscription.getStatut().estAdmis()) {
            effectifs.verifierPlace(nouvelle, (int) inscriptionRepository.countAdmis(nouvelle.getId()) + 1, dto.depasser());
        }
        passer(inscription, nouvelle, dto.motif().trim());
        repository.flush();
        return historique(inscription.getEleve().getId());
    }

    /** Sans vérifier la place : l'appelant l'a fait pour l'ensemble des changements. */
    void passer(Inscription inscription, Classe nouvelle, String motif) {
        Classe ancienne = inscription.getClasse();
        Eleve eleve = inscription.getEleve();
        inscription.setClasse(nouvelle);
        repository.save(ChangementClasse.builder().inscription(inscription).ancienneClasse(ancienne).nouvelleClasse(nouvelle).dateEffet(LocalDate.now()).motif(motif)
                .decidePar(auteur.utilisateur()).enregistreLe(LocalDateTime.now()).build());
        auteur.tracer("TRANSFERT_CLASSE", "Inscription", inscription.getId(), ancienne.getNom(), nouvelle.getNom() + " (motif : " + motif + ")");
        if (inscription.getStatut().estAdmis()) {
            Map<UUID, Utilisateur> comptes = new LinkedHashMap<>();
            if (eleve.getUtilisateur() != null) {
                comptes.put(eleve.getUtilisateur().getId(), eleve.getUtilisateur());
            }
            tuteurRepository.findByEleveId(eleve.getId()).stream().map(Tuteur::getUtilisateur).filter(java.util.Objects::nonNull).forEach(u -> comptes.put(u.getId(), u));
            comptes.values().forEach(u -> notifications.signaler(u, "Changement de classe", eleve.getPrenom() + " " + eleve.getNom() + " passe de " + ancienne.getNom() + " en " + nouvelle.getNom() + ".",
                    "/espace-eleve/emploi-du-temps", inscription.getId()));
        }
    }

    @Transactional(readOnly = true)
    public List<ChangementDto> historique(UUID eleveId) {
        return repository.findByInscriptionEleveIdOrderByEnregistreLeDesc(eleveId).stream().map(c -> new ChangementDto(c.getId(), c.getAncienneClasse().getNom(), c.getNouvelleClasse().getNom(), c.getDateEffet(),
                c.getMotif(), c.getDecidePar() == null ? null : c.getDecidePar().getPrenom() + " " + c.getDecidePar().getNom(), c.getEnregistreLe())).toList();
    }
}
