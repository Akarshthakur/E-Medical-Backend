package com.emedical.prescription;

import com.emedical.appointment.VisitMapper;
import com.emedical.auth.UserIdentity;
import com.emedical.billing.PaymentSettings;
import com.emedical.prescription.PrescriptionView.ItemView;
import org.springframework.stereotype.Component;

@Component
public class PrescriptionMapper {

    private final VisitMapper visits;
    private final PaymentSettings payment;

    public PrescriptionMapper(VisitMapper visits, PaymentSettings payment) {
        this.visits = visits;
        this.payment = payment;
    }

    public PrescriptionView view(PrescriptionEntity prescription, UserIdentity viewer) {
        boolean showPrice = payment.showsPricesTo(viewer);
        return new PrescriptionView(prescription.getId(), prescription.getAppointment().getId(),
                prescription.getDiagnosis(), prescription.getAdvice(), prescription.getAllergyOverrideReason(),
                prescription.getStatus(), prescription.getCreatedAt(),
                visits.view(prescription.getAppointment(), prescription.getId(), viewer),
                prescription.getItems().stream()
                        .map(item -> new ItemView(item.getId(), item.getMedicine().getId(),
                                item.getMedicine().getName(), item.getDosage(), item.getDays(), item.getQuantity(),
                                showPrice ? item.getMedicine().getUnitPrice() : null,
                                item.getMedicine().getStock()))
                        .toList());
    }
}
