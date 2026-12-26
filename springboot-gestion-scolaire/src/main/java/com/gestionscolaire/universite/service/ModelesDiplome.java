package com.gestionscolaire.universite.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.Diplome;
import com.gestionscolaire.universite.model.FondDocument;
import com.gestionscolaire.universite.model.Formation;
import com.gestionscolaire.universite.model.ModeleDocument;
import com.gestionscolaire.universite.model.MoyenneSur;
import com.gestionscolaire.universite.model.ReglageDiplome;
import com.gestionscolaire.universite.model.TypeDocument;
import com.gestionscolaire.universite.repository.ModeleDocumentRepository;
import com.gestionscolaire.universite.repository.ReglageDiplomeRepository;
import com.gestionscolaire.universite.web.DiplomeDtos.FondDto;
import com.gestionscolaire.universite.web.DiplomeDtos.MaquetteDto;
import com.gestionscolaire.universite.web.DiplomeDtos.MentionDto;
import com.gestionscolaire.universite.web.DiplomeDtos.ModeleDto;
import com.gestionscolaire.universite.web.DiplomeDtos.ParametresDto;
import com.gestionscolaire.universite.web.DiplomeDtos.ReglageDiplomeDto;
import com.gestionscolaire.universite.web.DiplomeDtos.ZoneDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Règles des diplômes et textes des documents, que chaque université adapte sans développeur (EF-DIP-02). */
@Service
@RequiredArgsConstructor
@Transactional
public class ModelesDiplome {

    /** Ce qu'un modèle peut contenir entre accolades. */
    static final List<String> MOTS = List.of("nom", "prenom", "ne", "date_naissance", "lieu_naissance", "matricule", "diplome", "formation", "domaine", "mention_formation",
            "specialite", "mention", "moyenne", "credits", "annee", "date_obtention", "universite");
    private static final List<String> MOTS_MAQUETTE = Stream.concat(MOTS.stream(), DessinMaquette.MOTS.stream()).toList();
    private static final Pattern MOT = Pattern.compile("\\{([^{}]*)}");

    private static final String CORPS_ATTESTATION = """
            L'université atteste que
            # {prenom} {nom}
            {ne} le {date_naissance} à {lieu_naissance}
            matricule {matricule}
            a obtenu le diplôme de
            # {diplome}
            {formation}
            Domaine : {domaine}
            Spécialité : {specialite}
            Année académique {annee}, {credits} crédits
            Mention : {mention}
            Cette attestation est délivrée pour servir et valoir ce que de droit.""";
    private static final String CORPS_DIPLOME = """
            Vu les procès-verbaux des jurys, le diplôme de
            # {diplome}
            {formation}
            Domaine : {domaine}
            Spécialité : {specialite}
            est décerné à
            # {prenom} {nom}
            {ne} le {date_naissance} à {lieu_naissance}
            au titre de l'année académique {annee}
            Mention : {mention}""";
    private static final String CORPS_SUPPLEMENT = """
            Ce document accompagne le diplôme. Il décrit le parcours, les crédits et les compétences de l'étudiant.""";

    private final ReglageDiplomeRepository reglageRepository;
    private final ModeleDocumentRepository modeleRepository;
    private final FondsDocument fonds;
    private final SignaturesDocument signatures;
    private final ContexteUniversite contexte;
    private final ObjectMapper json;

    @Transactional(readOnly = true)
    public ParametresDto parametres() {
        Map<TypeDocument, ModeleDocument> modeles = valides();
        return new ParametresDto(reglage(), Arrays.stream(TypeDocument.values()).map(t -> modeles.containsKey(t) ? pourEcran(modeles.get(t)) : propose(t)).toList(), MOTS, DessinMaquette.MOTS);
    }

    Map<TypeDocument, ModeleDocument> valides() {
        return modeleRepository.findByEtablissementId(TenantContext.get()).stream().collect(Collectors.toMap(ModeleDocument::getType, m -> m));
    }

    private static ModeleDto propose(TypeDocument type) {
        return new ModeleDto(type, "", switch (type) {
            case ATTESTATION -> "ATTESTATION DE RÉUSSITE";
            case DIPLOME -> "DIPLÔME";
            case SUPPLEMENT -> "SUPPLÉMENT AU DIPLÔME";
        }, switch (type) {
            case ATTESTATION -> CORPS_ATTESTATION;
            case DIPLOME -> CORPS_DIPLOME;
            case SUPPLEMENT -> CORPS_SUPPLEMENT;
        }, "", "", null, null, type == TypeDocument.DIPLOME, null, null, null, null, null);
    }

    // --- Règles ---

    ReglageDiplomeDto reglage() {
        return reglageRepository.findById(TenantContext.get()).map(r -> new ReglageDiplomeDto(r.isSoldeExige(), r.getQuitus().lines().toList(), r.getMoyenneSur(),
                r.getMentions().lines().map(l -> new MentionDto(l.substring(l.indexOf(' ') + 1), new BigDecimal(l.substring(0, l.indexOf(' '))))).toList()))
                .orElseGet(() -> new ReglageDiplomeDto(true, List.of("Bibliothèque"), MoyenneSur.FORMATION, List.of(mention("Passable", 10), mention("Assez bien", 12), mention("Bien", 14),
                        mention("Très bien", 16))));
    }

    private static MentionDto mention(String nom, int seuil) {
        return new MentionDto(nom, BigDecimal.valueOf(seuil));
    }

    /** Vaut pour les prochains documents : ceux du registre ne changent pas. */
    public ParametresDto regler(ReglageDiplomeDto dto) {
        List<String> quitus = dto.quitus().stream().map(ModelesDiplome::uneLigne).toList();
        if (new HashSet<>(quitus.stream().map(String::toLowerCase).toList()).size() < quitus.size()) {
            throw new RegleGestionException("Un service n'apparaît qu'une fois dans la liste.");
        }
        if (new TreeSet<>(dto.mentions().stream().map(MentionDto::seuil).toList()).size() < dto.mentions().size()) {
            throw new RegleGestionException("Deux mentions ne peuvent pas commencer à la même moyenne.");
        }
        String avant = decrire(reglage());
        reglageRepository.saveAndFlush(ReglageDiplome.builder().etablissementId(TenantContext.get()).soldeExige(dto.soldeExige()).quitus(String.join("\n", quitus))
                .moyenneSur(dto.moyenneSur()).mentions(dto.mentions().stream().sorted(Comparator.comparing(MentionDto::seuil))
                        .map(m -> m.seuil().toPlainString() + " " + uneLigne(m.nom())).collect(Collectors.joining("\n"))).build());
        contexte.tracer("REGLAGE_DIPLOMES", "Etablissement", TenantContext.get(), avant, decrire(reglage()));
        return parametres();
    }

    private static String uneLigne(String texte) {
        return texte.trim().replaceAll("\\s+", " ");
    }

    private static String decrire(ReglageDiplomeDto r) {
        return "Frais payés " + (r.soldeExige() ? "exigés" : "non exigés") + " ; quitus : " + String.join(", ", r.quitus()) + " ; mention sur "
                + (r.moyenneSur() == MoyenneSur.FORMATION ? "toute la formation" : "la dernière année") + " : "
                + r.mentions().stream().map(m -> m.nom() + " à partir de " + m.seuil().toPlainString()).collect(Collectors.joining(", "));
    }

    /** Mention d'une moyenne : la plus haute atteinte ; absente sans moyenne. */
    static String mention(BigDecimal moyenne, List<MentionDto> mentions) {
        return moyenne == null ? null : mentions.stream().filter(m -> moyenne.compareTo(m.seuil()) >= 0).max(Comparator.comparing(MentionDto::seuil)).map(MentionDto::nom).orElse(null);
    }

    // --- Modèles ---

    public ParametresDto valider(ModeleDto dto) {
        ModeleDto verifie = verifier(dto);
        ModeleDocument modele = Optional.ofNullable(valides().get(dto.type())).orElseGet(() -> ModeleDocument.builder().type(dto.type()).build());
        String avant = modele.getId() == null ? null : decrire(modele);
        modele.setEntete(verifie.entete());
        modele.setTitre(verifie.titre());
        modele.setCorps(verifie.corps());
        modele.setSignataire(verifie.signataire());
        modele.setFonction(verifie.fonction());
        modele.setSecondSignataire(verifie.secondSignataire());
        modele.setSecondeFonction(verifie.secondeFonction());
        modele.setPaysage(verifie.paysage());
        modele.setFondId(verifie.maquette() == null ? null : verifie.maquette().fondId());
        modele.setMaquette(verifie.maquette() == null ? null : ecrire(verifie.maquette()));
        modele.setSignatureId(verifie.signatureId());
        modele.setSecondeSignatureId(verifie.secondeSignatureId());
        modele.setValideParId(contexte.utilisateurId());
        modele.setValideLe(LocalDateTime.now());
        modele = modeleRepository.saveAndFlush(modele);
        contexte.tracer("VALIDATION_MODELE", "ModeleDocument", modele.getId(), avant, decrire(modele));
        return parametres();
    }

    /** Un modèle prêt à servir : mots connus, signataires complets. */
    ModeleDto verifier(ModeleDto dto) {
        MaquetteDto maquette = dto.maquette() == null ? null : verifierMaquette(dto);
        if (maquette == null) {
            verifierMots(dto.corps(), MOTS);
        }
        if (maquette == null && dto.type() != TypeDocument.SUPPLEMENT && !(dto.corps().contains("{nom}") && dto.corps().contains("{diplome}"))) {
            throw new RegleGestionException("Le texte doit contenir au moins {nom} et {diplome}.");
        }
        String second = AdmissionService.vide(dto.secondSignataire());
        String fonction = AdmissionService.vide(dto.secondeFonction());
        if ((second == null) != (fonction == null)) {
            throw new RegleGestionException("Indiquez le nom et la fonction du second signataire, ou aucun des deux.");
        }
        signatures.verifier(dto.signatureId(), dto.signataire().trim());
        signatures.verifier(dto.secondeSignatureId(), second);
        return new ModeleDto(dto.type(), AdmissionService.vide(dto.entete()), dto.titre().trim(), dto.corps().trim(), dto.signataire().trim(), dto.fonction().trim(), second, fonction,
                dto.type() != TypeDocument.SUPPLEMENT && dto.paysage(), maquette, dto.signatureId(), dto.secondeSignatureId(), null, null);
    }

    private static void verifierMots(String texte, List<String> connus) {
        Matcher mots = MOT.matcher(texte);
        while (mots.find()) {
            if (!connus.contains(mots.group(1))) {
                throw new RegleGestionException("DoniSo ne connaît pas {" + mots.group(1) + "}. Choisissez un mot de la liste.");
            }
        }
    }

    /** Une maquette prête à servir : tout tient sur la feuille, et le document reste vérifiable. */
    private MaquetteDto verifierMaquette(ModeleDto dto) {
        MaquetteDto maquette = dto.maquette();
        if (dto.type() == TypeDocument.SUPPLEMENT) {
            throw new RegleGestionException("Le supplément a plusieurs pages : DoniSo le met en page lui-même.");
        }
        FondDocument fond = fonds.fond(maquette.fondId());
        for (ZoneDto z : maquette.zones()) {
            if (z.avecTexte()) {
                if (AdmissionService.vide(z.texte()) == null) {
                    throw new RegleGestionException("Un texte de la maquette est vide : remplissez-le ou retirez-le.");
                }
                verifierMots(z.texte(), MOTS_MAQUETTE);
            }
            double bas = z.y() + (z.qr() ? z.largeur() : z.signature() > 0 ? z.largeur() * ZoneDto.HAUTEUR_SIGNATURE : z.taille() / FondsDocument.POINT);
            // Un dixième de millimètre près : les tailles sont arrondies.
            if (z.x() + z.largeur() > fond.getLargeur().doubleValue() + 0.1 || bas > fond.getHauteur().doubleValue() + 0.1) {
                throw new RegleGestionException((z.qr() ? "Le QR code" : z.signature() > 0 ? "Une signature" : "« " + z.texte().lines().findFirst().orElse("").trim() + " »") + " sort de la feuille.");
            }
        }
        String textes = maquette.zones().stream().filter(ZoneDto::avecTexte).map(ZoneDto::texte).collect(Collectors.joining("\n"));
        if (!textes.contains("{nom}") || !textes.contains("{numero}") || !textes.contains("{diplome}") && !textes.contains("{formation}")) {
            throw new RegleGestionException("La maquette doit porter au moins {nom}, {numero}, et {diplome} ou {formation}.");
        }
        List<ZoneDto> qr = maquette.zones().stream().filter(ZoneDto::qr).toList();
        if (qr.size() != 1 || qr.get(0).largeur() < 15) {
            throw new RegleGestionException("Placez un QR code d'au moins 15 mm de côté : il sert à vérifier le document.");
        }
        for (int rang = 1; rang <= 2; rang++) {
            int r = rang;
            long places = maquette.zones().stream().filter(z -> z.signature() == r).count();
            if (places > 1 || places == 0 && (rang == 1 ? dto.signatureId() : dto.secondeSignatureId()) != null) {
                throw new RegleGestionException("Placez une fois la signature de " + (rang == 1 ? dto.signataire() : dto.secondSignataire()) + " sur la maquette.");
            }
        }
        return new MaquetteDto(maquette.fondId(), maquette.imprimerFond(), maquette.zones(), null);
    }

    private static String decrire(ModeleDocument m) {
        return (m.getMaquette() == null ? m.getTitre() + "\n" + m.getCorps() : "maquette " + m.getMaquette()) + "\n" + m.getSignataire() + (m.getSignatureId() == null ? "" : ", signature " + m.getSignatureId())
                + (m.getSecondeSignatureId() == null ? "" : "\n" + m.getSecondSignataire() + ", signature " + m.getSecondeSignatureId());
    }

    private String ecrire(MaquetteDto maquette) {
        try {
            return json.writeValueAsString(maquette);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private MaquetteDto lire(ModeleDocument m) {
        if (m.getMaquette() == null) {
            return null;
        }
        try {
            return json.readValue(m.getMaquette(), MaquetteDto.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Avec la taille et le nom de la maquette, dont l'écran a besoin. */
    private ModeleDto pourEcran(ModeleDocument modele) {
        ModeleDto m = toDto(modele);
        if (m.maquette() == null) {
            return m;
        }
        FondDocument f = fonds.fond(modele.getFondId());
        return new ModeleDto(m.type(), m.entete(), m.titre(), m.corps(), m.signataire(), m.fonction(), m.secondSignataire(), m.secondeFonction(), m.paysage(),
                new MaquetteDto(f.getId(), m.maquette().imprimerFond(), m.maquette().zones(), new FondDto(f.getId(), f.getNom(), f.getLargeur(), f.getHauteur())), m.signatureId(), m.secondeSignatureId(), m.validePar(), m.valideLe());
    }

    ModeleDto toDto(ModeleDocument m) {
        return new ModeleDto(m.getType(), m.getEntete(), m.getTitre(), m.getCorps(), m.getSignataire(), m.getFonction(), m.getSecondSignataire(), m.getSecondeFonction(), m.isPaysage(), lire(m), m.getSignatureId(), m.getSecondeSignatureId(),
                contexte.nomComplet(m.getValideParId()), m.getValideLe());
    }

    /** Remplit les lignes d'un modèle. Une ligne dont une information manque n'est pas imprimée. */
    static List<String> remplir(String corps, Map<String, String> valeurs) {
        List<String> lignes = new ArrayList<>();
        for (String ligne : corps.lines().toList()) {
            Matcher mots = MOT.matcher(ligne);
            boolean complete = mots.results().allMatch(m -> valeurs.get(m.group(1)) != null);
            if (complete) {
                lignes.add(MOT.matcher(ligne).replaceAll(m -> Matcher.quoteReplacement(valeurs.get(m.group(1)))).trim());
            }
        }
        return lignes;
    }

    static String diplome(Formation f) {
        return f.getDiplome() == Diplome.AUTRE ? f.getIntitule() : switch (f.getDiplome()) {
            case LICENCE -> "Licence";
            case LICENCE_PRO -> "Licence professionnelle";
            case MASTER -> "Master";
            default -> "Doctorat";
        };
    }
}
