package com.campus.service.core.pattern.chain;

import com.campus.service.core.model.HardwareIssue;
import com.campus.service.core.model.SupportTicket;
import com.campus.service.core.model.Technician;
import com.campus.service.core.model.UrgentFacilityIssue;
import com.campus.service.core.repository.TechnicianRepository;

import java.util.List;

/**
 * Sorumluluk Zinciri 2. Halkası: Junior Teknisyen Atama İşleyicisi (Chain of Responsibility).
 *
 * <p><b>İş Kuralı:</b> Zorluk derecesi {@code <= 5} olan ve {@link Technician#canHandle(SupportTicket)} kontrolünden
 * geçen talepleri en düşük iş yüküne sahip {@code JuniorTech}'e atar; yetkiyi aşan talepleri reddederek
 * gerekçesiyle birlikte {@link SeniorTechHandler} halkasına devreder.</p>
 */
public class JuniorTechHandler extends TicketHandler {
    private final TechnicianRepository technicianRepository;

    public JuniorTechHandler(TechnicianRepository technicianRepository) {
        this.technicianRepository = technicianRepository;
    }

    @Override
    protected Technician handle(SupportTicket ticket, List<String> traceSteps) {
        List<Technician> juniors = technicianRepository.findByRank("JuniorTech");

        for (Technician tech : juniors) {
            if (ticket.getDifficultyLevel() <= 5 && tech.canHandle(ticket)) {
                traceSteps.add(String.format(
                        "JuniorTechHandler: Uygunluk doğrulandı (Zorluk: %d <= Limit: %d) -> %s (%s) atandı.",
                        ticket.getDifficultyLevel(), tech.getMaxDifficultyLimit(),
                        tech.getFullName(), tech.getRankTitle()
                ));
                return tech;
            }
        }

        String reason;
        if (ticket instanceof UrgentFacilityIssue) {
            reason = "Acil Tesis/SLA talebi Junior yetkisini aşıyor";
        } else if (ticket instanceof HardwareIssue hw && hw.requiresSeniorCostApproval()) {
            reason = String.format("Garanti dışı parça maliyeti (%.2f TL) Senior onayı gerektiriyor", hw.getEffectivePartCost());
        } else {
            reason = String.format("Zorluk: %d > Junior Limit: 5", ticket.getDifficultyLevel());
        }

        traceSteps.add("JuniorTechHandler: Reddetti (" + reason + ") -> SeniorTechHandler halkasına devrediliyor.");

        if (nextHandler != null) {
            return nextHandler.handle(ticket, traceSteps);
        }
        return null;
    }
}
