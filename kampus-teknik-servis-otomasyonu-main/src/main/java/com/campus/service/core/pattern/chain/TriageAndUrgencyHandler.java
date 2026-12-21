package com.campus.service.core.pattern.chain;

import com.campus.service.core.model.HardwareIssue;
import com.campus.service.core.model.SupportTicket;
import com.campus.service.core.model.Technician;
import com.campus.service.core.model.UrgentFacilityIssue;

import java.util.List;

/**
 * Sorumluluk Zinciri 1. Halkası: Ön Analiz ve Aciliyet Sınıflandırıcı (Chain of Responsibility).
 *
 * <p><b>İş Kuralı:</b> Gelen talebin polimorfik türünü inceler; {@link UrgentFacilityIssue} tespit edildiğinde
 * zorluk derecesini otomatik olarak en az {@code 9}'a yükselterek doğrudan {@code SeniorTech} halkasına ulaşmasını garanti eder.</p>
 */
public class TriageAndUrgencyHandler extends TicketHandler {

    @Override
    protected Technician handle(SupportTicket ticket, List<String> traceSteps) {
        int originalDifficulty = ticket.getDifficultyLevel();

        if (ticket instanceof UrgentFacilityIssue uf) {
            if (ticket.getDifficultyLevel() < 9) {
                ticket.setDifficultyLevel(9);
            }
            traceSteps.add(String.format(
                    "TriageAndUrgencyHandler: %s tespit edildi (Blok: %s, SLA: %d dk). Zorluk %d -> %d yükseltildi, Öncelik Skoru: %d.",
                    ticket.getSimpleClassName(), uf.getBuildingBlock(), uf.getSlaMinutes(),
                    originalDifficulty, ticket.getDifficultyLevel(), ticket.calculatePriorityScore()
            ));
        } else if (ticket instanceof HardwareIssue hw && hw.requiresSeniorCostApproval()) {
            traceSteps.add(String.format(
                    "TriageAndUrgencyHandler: %s analiz edildi (Garanti dışı yüksek maliyet: %.2f TL, Zorluk: %d). Üst onay gerekiyor.",
                    ticket.getSimpleClassName(), hw.getEffectivePartCost(), ticket.getDifficultyLevel()
            ));
        } else {
            traceSteps.add(String.format(
                    "TriageAndUrgencyHandler: %s analiz edildi (Zorluk: %d, Öncelik Skoru: %d). Bir sonraki halkaya iletiliyor.",
                    ticket.getSimpleClassName(), ticket.getDifficultyLevel(), ticket.calculatePriorityScore()
            ));
        }

        if (nextHandler != null) {
            return nextHandler.handle(ticket, traceSteps);
        }
        return null;
    }
}
