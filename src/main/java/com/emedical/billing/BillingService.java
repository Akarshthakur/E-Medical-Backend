package com.emedical.billing;

import com.emedical.appointment.AppointmentEntity;
import com.emedical.appointment.VisitMapper;
import com.emedical.appointment.VisitView;
import com.emedical.auth.UserIdentity;
import com.emedical.common.ApiException;
import com.emedical.lab.LabOrderRepository;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Optional module. While payment is off, it makes no bills and accepts no payments. */
@Service
public class BillingService {

    public record BillView(Long id, Long appointmentId, BigDecimal consultationFee, BigDecimal labTotal,
            BigDecimal medicineTotal, BigDecimal total, BigDecimal paidAmount, BillStatus status, VisitView visit) {
    }

    private final BillRepository bills;
    private final LabOrderRepository labOrders;
    private final VisitMapper mapper;
    private final PaymentSettings payment;

    public BillingService(BillRepository bills, LabOrderRepository labOrders, VisitMapper mapper,
            PaymentSettings payment) {
        this.bills = bills;
        this.labOrders = labOrders;
        this.mapper = mapper;
        this.payment = payment;
    }

    @Transactional
    public void createFor(AppointmentEntity visit) {
        if (payment.enabled()) {
            bills.save(new BillEntity(visit, visit.getSlot().getDoctor().getFee(),
                    labOrders.totalPrice(visit.getId())));
        }
    }

    @Transactional
    public void addMedicines(Long appointmentId, BigDecimal amount) {
        if (payment.enabled()) {
            // A visit that ended while payment was off has no bill and stays free
            bills.lockByAppointmentId(appointmentId).ifPresent(bill -> bill.addMedicines(amount));
        }
    }

    @Transactional(readOnly = true)
    public List<BillView> mine(UserIdentity user) {
        if (!payment.enabled()) {
            return List.of();
        }
        return bills.findForPatient(user.userId()).stream().map(bill -> view(bill, user)).toList();
    }

    /** Test payment only. No real money is taken. */
    @Transactional
    public BillView pay(UserIdentity user, Long id) {
        if (!payment.enabled()) {
            throw ApiException.conflict("PAYMENT_OFF", "Payment is off. All services are free.");
        }
        BillEntity bill = bills.lockById(id).orElseThrow(() -> ApiException.notFound("Bill"));
        if (!bill.getAppointment().getPatient().getUser().getId().equals(user.userId())) {
            throw ApiException.forbidden();
        }
        if (bill.getStatus() == BillStatus.PAID) {
            throw ApiException.conflict("ALREADY_PAID", "This bill is already paid.");
        }
        bill.pay();
        return view(bill, user);
    }

    private BillView view(BillEntity bill, UserIdentity user) {
        return new BillView(bill.getId(), bill.getAppointment().getId(), bill.getConsultationFee(),
                bill.getLabTotal(), bill.getMedicineTotal(), bill.getTotal(), bill.getPaidAmount(),
                bill.getStatus(), mapper.view(bill.getAppointment(), user));
    }
}
