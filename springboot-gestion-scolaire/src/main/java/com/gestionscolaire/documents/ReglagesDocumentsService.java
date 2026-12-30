package com.gestionscolaire.documents;

import com.gestionscolaire.dto.DocumentsDtos.ModeleDto;
import com.gestionscolaire.dto.DocumentsDtos.ModeleSaisieDto;
import com.gestionscolaire.dto.DocumentsDtos.ReglageDocumentDto;
import com.gestionscolaire.dto.DocumentsDtos.ReglagesDocumentsDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.fichier.SignatureFichier;
import com.gestionscolaire.model.ModeleDocumentScolaire;
import com.gestionscolaire.model.ReglageDocument;
import com.gestionscolaire.model.enums.TypeDocumentScolaire;
import com.gestionscolaire.repository.ModeleDocumentScolaireRepository;
import com.gestionscolaire.repository.ReglageDocumentRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** En-tête, signature, cachet et textes des documents, réglés par la direction (DOC-03). */
@Service
@RequiredArgsConstructor
@Transactional
public class ReglagesDocumentsService {

    private static final Set<String> IMAGES = Set.of("image/png", "image/jpeg");
    private static final int TAILLE_MAX = 1024 * 1024;

    private final ReglageDocumentRepository reglageRepository;
    private final ModeleDocumentScolaireRepository modeleRepository;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public ReglageDocument courant() {
        return reglageRepository.findById(TenantContext.get()).orElseGet(() -> ReglageDocument.builder().etablissementId(TenantContext.get()).enTete(ModelesDepart.EN_TETE).build());
    }

    @Transactional(readOnly = true)
    public ReglagesDocumentsDto lire() {
        ReglageDocument r = courant();
        Map<TypeDocumentScolaire, ModeleDocumentScolaire> reecrits = modeleRepository.findByEtablissementId(TenantContext.get()).stream().collect(Collectors.toMap(ModeleDocumentScolaire::getType, Function.identity()));
        return new ReglagesDocumentsDto(new ReglageDocumentDto(r.getEnTete(), r.getVille(), r.getSignataire(), r.getFonctionSignataire(), r.isVisibleFamilles()), r.getSignature() != null, r.getCachet() != null,
                Arrays.stream(TypeDocumentScolaire.values()).map(t -> {
                    ModelesDepart.Modele m = modele(t, reecrits.get(t));
                    return new ModeleDto(t, t.getLibelle(), m.titre(), m.texte(), reecrits.containsKey(t), ModelesDepart.variablesDto(t));
                }).toList());
    }

    @Transactional(readOnly = true)
    ModelesDepart.Modele modele(TypeDocumentScolaire type) {
        return modele(type, modeleRepository.findById(new ModeleDocumentScolaire.Cle(TenantContext.get(), type)).orElse(null));
    }

    private static ModelesDepart.Modele modele(TypeDocumentScolaire type, ModeleDocumentScolaire reecrit) {
        return reecrit == null ? ModelesDepart.depart(type) : new ModelesDepart.Modele(reecrit.getTitre(), reecrit.getTexte());
    }

    public ReglagesDocumentsDto enregistrer(ReglageDocumentDto dto) {
        ReglageDocument r = courant();
        r.setEnTete(net(dto.enTete()));
        r.setVille(net(dto.ville()));
        r.setSignataire(net(dto.signataire()));
        r.setFonctionSignataire(net(dto.fonctionSignataire()));
        r.setVisibleFamilles(dto.visibleFamilles());
        reglageRepository.save(r);
        auteur.tracer("REGLAGE_DOCUMENTS", "Etablissement", TenantContext.get(), null, "En-tête et signataire, familles : " + (dto.visibleFamilles() ? "oui" : "non"));
        return lire();
    }

    public ReglagesDocumentsDto ecrire(TypeDocumentScolaire type, ModeleSaisieDto dto) {
        ModelesDepart.verifier(type, dto.titre() + dto.texte());
        modeleRepository.save(new ModeleDocumentScolaire(TenantContext.get(), type, dto.titre().trim(), dto.texte().strip()));
        auteur.tracer("MODELE_DOCUMENT", "Etablissement", TenantContext.get(), null, type.getLibelle());
        modeleRepository.flush();
        return lire();
    }

    public ReglagesDocumentsDto revenir(TypeDocumentScolaire type) {
        modeleRepository.findById(new ModeleDocumentScolaire.Cle(TenantContext.get(), type)).ifPresent(modeleRepository::delete);
        auteur.tracer("MODELE_DOCUMENT", "Etablissement", TenantContext.get(), type.getLibelle(), "texte de départ");
        modeleRepository.flush();
        return lire();
    }

    /** quoi : « signature » ou « cachet ». Gardées en base : le disque du serveur est effacé à chaque mise en ligne. */
    public ReglagesDocumentsDto deposer(String quoi, MultipartFile fichier) {
        if (fichier == null || fichier.isEmpty()) {
            throw new RegleGestionException("Aucun fichier reçu.");
        }
        String type = fichier.getContentType() == null ? "" : fichier.getContentType().toLowerCase();
        if (!IMAGES.contains(type)) {
            throw new RegleGestionException("Choisissez une image PNG ou JPEG.");
        }
        if (fichier.getSize() > TAILLE_MAX) {
            throw new RegleGestionException("L'image dépasse 1 Mo.");
        }
        SignatureFichier.verifier(fichier, type);
        try {
            return poser(quoi, fichier.getBytes());
        } catch (IOException e) {
            throw new RegleGestionException("Cette image est illisible.");
        }
    }

    public ReglagesDocumentsDto retirer(String quoi) {
        return poser(quoi, null);
    }

    private ReglagesDocumentsDto poser(String quoi, byte[] image) {
        ReglageDocument r = courant();
        verifierNom(quoi);
        if (quoi.equals("signature")) {
            r.setSignature(image);
        } else {
            r.setCachet(image);
        }
        reglageRepository.save(r);
        auteur.tracer("REGLAGE_DOCUMENTS", "Etablissement", TenantContext.get(), null, quoi + (image == null ? " : image retirée" : " : image déposée"));
        return lire();
    }

    @Transactional(readOnly = true)
    public byte[] image(String quoi) {
        verifierNom(quoi);
        byte[] image = quoi.equals("signature") ? courant().getSignature() : courant().getCachet();
        if (image == null) {
            throw new ResourceNotFoundException("Aucune image.");
        }
        return image;
    }

    private static void verifierNom(String quoi) {
        if (!Set.of("signature", "cachet").contains(quoi)) {
            throw new ResourceNotFoundException("Cette image n'existe pas.");
        }
    }

    private static String net(String texte) {
        return texte == null || texte.isBlank() ? null : texte.strip();
    }
}
