package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.SignatureImportee;
import com.gestionscolaire.universite.repository.SignatureImporteeRepository;
import com.gestionscolaire.universite.web.DiplomeDtos.SignatureDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDateTime;
import java.util.UUID;

/** Signatures scannées des signataires (EF-DIP-02). Seule la direction les importe et les voit. */
@Service
@RequiredArgsConstructor
@Transactional
public class SignaturesDocument {

    private final SignatureImporteeRepository signatureRepository;
    private final ContexteUniversite contexte;

    public SignatureDto deposer(MultipartFile fichier, String titulaire) {
        String nom = AdmissionService.vide(titulaire);
        if (nom == null || nom.length() > 120) {
            throw new RegleGestionException("Écrivez d'abord le nom du signataire.");
        }
        byte[] image = FichierImporte.lire(fichier, "La signature", f -> png(FichierImporte.image(f)));
        signatureRepository.retirerInutiles(TenantContext.get(), LocalDateTime.now().minusDays(1));
        SignatureImportee s = signatureRepository.saveAndFlush(SignatureImportee.builder().titulaire(nom).image(image).deposeParId(contexte.utilisateurId()).deposeLe(LocalDateTime.now()).build());
        contexte.tracer("IMPORT_SIGNATURE", "SignatureImportee", s.getId(), null, nom);
        return new SignatureDto(s.getId());
    }

    private static byte[] png(BufferedImage scan) {
        try (ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            ImageIO.write(DetourageSignature.detourer(scan), "png", sortie);
            return sortie.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Transactional(readOnly = true)
    public byte[] image(UUID id) {
        return signature(id).getImage();
    }

    /** Une signature ne passe pas d'une personne à une autre quand le nom change. */
    void verifier(UUID id, String nom) {
        if (id == null) {
            return;
        }
        SignatureImportee s = signature(id);
        if (nom == null || !s.getTitulaire().equalsIgnoreCase(nom)) {
            throw new RegleGestionException("La signature importée est celle de " + s.getTitulaire() + ". Retirez-la, ou importez celle de " + (nom == null ? "l'autre signataire" : nom) + ".");
        }
    }

    private SignatureImportee signature(UUID id) {
        return signatureRepository.findByIdAndEtablissementId(id, TenantContext.get()).orElseThrow(() -> new ResourceNotFoundException("Signature", id));
    }
}
