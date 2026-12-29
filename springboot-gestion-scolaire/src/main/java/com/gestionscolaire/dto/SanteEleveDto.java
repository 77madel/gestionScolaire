package com.gestionscolaire.dto;

import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record SanteEleveDto(@Size(max = 2000) String informationsUrgence, @Size(max = 2000) String besoinsParticuliers,
                            @Size(max = 200) String contactUrgence, LocalDateTime modifieLe) {}
