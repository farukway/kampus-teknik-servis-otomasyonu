package com.campus.service.core.pattern.chain;

import com.campus.service.core.model.SupportTicket;
import com.campus.service.core.model.Technician;
import com.campus.service.core.repository.TechnicianRepository;

import java.util.List;

/**
 * Sorumluluk Zinciri 3. Halkası: Kıdemli (Senior) Teknisyen Atama İşleyicisi (Chain of Responsibility).
 *
 * <p><b>İş Kuralı:</b> Zorluk derecesi {@code 6..10} olan karmaşık arızaları, garanti dışı yüksek maliyetli
 * donanım taleplerini ve tüm {@code UrgentFacilityIssue} kayıtlarını en uygun {@code SeniorTech}'e atar.</p>
 */
public class SeniorTechHandler extends TicketHandler {
    private final TechnicianRepository technicianRepository;

    public SeniorTechHandler(TechnicianRepository technicianRepository) {
        this.technicianRepository = technicianRepository;
    }

    @Override
    protected Technician handle(SupportTicket ticket, List<String> traceSteps) {
        List<Technician> seniors = technicianRepository.findByRank("SeniorTech");

        for (Technician tech : seniors) {
            if (tech.canHandle(ticket)) {
                traceSteps.add(String.format(
                        "SeniorTechHandler: Üst düzey yetki onaylandı (Zorluk: %d, Tür: %s) -> %s (%s) atandı.",
                        ticket.getDifficultyLevel(), ticket.getSimpleClassName(),
                        tech.getFullName(), tech.getRankTitle()
                ));
                return tech;
            }
        }

        traceSteps.add("SeniorTechHandler: Uygun SeniorTech bulunamadı.");
        if (nextHandler != null) {
            return nextHandler.handle(ticket, traceSteps);
        }
        return null;
    }
}
