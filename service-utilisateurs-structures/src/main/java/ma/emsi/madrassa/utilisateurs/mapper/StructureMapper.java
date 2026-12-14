package ma.emsi.madrassa.utilisateurs.mapper;

import ma.emsi.madrassa.utilisateurs.dto.InternalStructureResponse;
import ma.emsi.madrassa.utilisateurs.dto.StructureResponse;
import ma.emsi.madrassa.utilisateurs.entity.StatutStructure;
import ma.emsi.madrassa.utilisateurs.entity.StructureBeneficiaire;
import org.springframework.stereotype.Component;

@Component
public class StructureMapper {

    public StructureResponse toResponse(StructureBeneficiaire structure) {
        return new StructureResponse(
                structure.getId(),
                structure.getNom(),
                structure.getType(),
                structure.getRegion(),
                structure.getVille(),
                structure.getContact(),
                structure.getStatut(),
                structure.getMotif(),
                structure.getDateValidation()
        );
    }

    public InternalStructureResponse toInternalResponse(StructureBeneficiaire structure) {
        return new InternalStructureResponse(
                structure.getId(),
                structure.getNom(),
                structure.getType(),
                structure.getStatut(),
                structure.getStatut() == StatutStructure.VALIDEE
        );
    }
}
