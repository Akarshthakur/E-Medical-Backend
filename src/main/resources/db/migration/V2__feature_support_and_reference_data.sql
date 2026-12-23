-- The original name of an uploaded file, shown to the user. The file on disk has a random name.
ALTER TABLE medical_records ADD COLUMN file_name VARCHAR(255) NOT NULL DEFAULT 'file';
ALTER TABLE lab_orders ADD COLUMN file_name VARCHAR(255);

-- Lets a cancelled appointment remove its own reminder
ALTER TABLE notifications ADD COLUMN appointment_id BIGINT REFERENCES appointments(id);

CREATE INDEX ix_appointments_patient ON appointments (patient_id);
CREATE INDEX ix_medical_records_patient ON medical_records (patient_id);
CREATE INDEX ix_prescription_items_prescription ON prescription_items (prescription_id);
CREATE INDEX ix_notifications_due ON notifications (send_at) WHERE status = 'PENDING';
CREATE INDEX ix_notifications_appointment ON notifications (appointment_id);
CREATE UNIQUE INDEX uq_patient_allergy_any_case ON patient_allergies (patient_id, lower(generic_name));

-- Audit rows are only added, never edited
CREATE FUNCTION reject_audit_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'audit_logs rows cannot be changed';
END;
$$;
CREATE TRIGGER audit_logs_append_only BEFORE UPDATE OR DELETE ON audit_logs
    FOR EACH ROW EXECUTE FUNCTION reject_audit_change();

-- Starting lists. Stock starts at 0: the pharmacist and the admin enter the real numbers.
INSERT INTO medicines (name, generic_name, unit_price, stock, reorder_level) VALUES
    ('Paracetamol 500 mg', 'Paracetamol', 1.50, 0, 100),
    ('Amoxicillin 500 mg', 'Amoxicillin', 7.00, 0, 50),
    ('Ibuprofen 400 mg', 'Ibuprofen', 2.00, 0, 50),
    ('Cetirizine 10 mg', 'Cetirizine', 1.75, 0, 40),
    ('Pantoprazole 40 mg', 'Pantoprazole', 6.50, 0, 40),
    ('ORS sachet', 'Oral rehydration salts', 20.00, 0, 20),
    ('Calamine lotion', 'Calamine', 85.00, 0, 10);

INSERT INTO lab_tests (name, price) VALUES
    ('Complete blood count', 250), ('Blood sugar (fasting)', 100), ('Thyroid profile', 450),
    ('Urine routine', 120), ('Chest X-ray', 350);

INSERT INTO blood_stock (blood_group, units) VALUES
    ('A+', 0), ('A-', 0), ('B+', 0), ('B-', 0), ('AB+', 0), ('AB-', 0), ('O+', 0), ('O-', 0);

-- EXAMPLE VALUES. A qualified doctor must review the limits and symptom words before real use.
INSERT INTO vital_limits (type, min_value, max_value) VALUES
    ('BP_SYSTOLIC', 90, 140), ('BP_DIASTOLIC', 60, 90), ('PULSE', 60, 100),
    ('OXYGEN', 95, 100), ('TEMPERATURE', 36, 37.8);

INSERT INTO symptom_rules (keyword, department_id, weight, emergency)
SELECT r.keyword, d.id, r.weight, FALSE
FROM (VALUES
    ('fever', 'General Medicine', 4), ('cough', 'General Medicine', 3), ('cold', 'General Medicine', 3), ('weakness', 'General Medicine', 2), ('vomiting', 'General Medicine', 3), ('headache', 'General Medicine', 3), ('stomach pain', 'General Medicine', 4), ('loose motion', 'General Medicine', 4), ('bukhar', 'General Medicine', 4), ('khansi', 'General Medicine', 3), ('बुखार', 'General Medicine', 4), ('खांसी', 'General Medicine', 3), ('सिर दर्द', 'General Medicine', 3), ('पेट दर्द', 'General Medicine', 4), ('उल्टी', 'General Medicine', 3),
    ('palpitations', 'Heart (Cardiology)', 5), ('high bp', 'Heart (Cardiology)', 4), ('blood pressure', 'Heart (Cardiology)', 4), ('fast heartbeat', 'Heart (Cardiology)', 5), ('ब्लड प्रेशर', 'Heart (Cardiology)', 4), ('घबराहट', 'Heart (Cardiology)', 2),
    ('skin', 'Skin (Dermatology)', 3), ('rash', 'Skin (Dermatology)', 5), ('itching', 'Skin (Dermatology)', 4), ('pimple', 'Skin (Dermatology)', 4), ('acne', 'Skin (Dermatology)', 5), ('khujli', 'Skin (Dermatology)', 4), ('खुजली', 'Skin (Dermatology)', 4), ('दाने', 'Skin (Dermatology)', 4), ('त्वचा', 'Skin (Dermatology)', 3),
    ('joint pain', 'Bones and joints (Orthopaedics)', 5), ('back pain', 'Bones and joints (Orthopaedics)', 4), ('knee', 'Bones and joints (Orthopaedics)', 4), ('fracture', 'Bones and joints (Orthopaedics)', 5), ('shoulder', 'Bones and joints (Orthopaedics)', 3), ('neck pain', 'Bones and joints (Orthopaedics)', 3), ('कमर दर्द', 'Bones and joints (Orthopaedics)', 4), ('घुटने', 'Bones and joints (Orthopaedics)', 4), ('जोड़ों', 'Bones and joints (Orthopaedics)', 5),
    ('my child', 'Children (Paediatrics)', 5), ('my baby', 'Children (Paediatrics)', 5), ('my son', 'Children (Paediatrics)', 3), ('my daughter', 'Children (Paediatrics)', 3), ('बच्चे', 'Children (Paediatrics)', 5), ('बच्चा', 'Children (Paediatrics)', 5),
    ('ear', 'Ear, nose and throat (ENT)', 4), ('throat', 'Ear, nose and throat (ENT)', 4), ('sore throat', 'Ear, nose and throat (ENT)', 3), ('nose', 'Ear, nose and throat (ENT)', 3), ('sinus', 'Ear, nose and throat (ENT)', 5), ('कान', 'Ear, nose and throat (ENT)', 4), ('गला', 'Ear, nose and throat (ENT)', 4), ('गले', 'Ear, nose and throat (ENT)', 4), ('नाक', 'Ear, nose and throat (ENT)', 3),
    ('eye', 'Eye (Ophthalmology)', 5), ('blurred vision', 'Eye (Ophthalmology)', 5), ('vision', 'Eye (Ophthalmology)', 4), ('आंख', 'Eye (Ophthalmology)', 5), ('आंखों', 'Eye (Ophthalmology)', 5),
    ('period', 'Women''s health (Gynaecology)', 5), ('pregnancy', 'Women''s health (Gynaecology)', 5), ('pregnant', 'Women''s health (Gynaecology)', 5), ('माहवारी', 'Women''s health (Gynaecology)', 5), ('गर्भ', 'Women''s health (Gynaecology)', 5)
) AS r (keyword, department, weight)
JOIN departments d ON d.name = r.department;

INSERT INTO symptom_rules (keyword, department_id, weight, emergency) VALUES
    ('chest pain', NULL, 1, TRUE),
    ('heart attack', NULL, 1, TRUE),
    ('stroke', NULL, 1, TRUE),
    ('unconscious', NULL, 1, TRUE),
    ('not breathing', NULL, 1, TRUE),
    ('cannot breathe', NULL, 1, TRUE),
    ('cant breathe', NULL, 1, TRUE),
    ('can t breathe', NULL, 1, TRUE),
    ('difficulty breathing', NULL, 1, TRUE),
    ('breathing difficulty', NULL, 1, TRUE),
    ('trouble breathing', NULL, 1, TRUE),
    ('short of breath', NULL, 1, TRUE),
    ('shortness of breath', NULL, 1, TRUE),
    ('breathless', NULL, 1, TRUE),
    ('heavy bleeding', NULL, 1, TRUE),
    ('seizure', NULL, 1, TRUE),
    ('face drooping', NULL, 1, TRUE),
    ('poison', NULL, 1, TRUE),
    ('suicide', NULL, 1, TRUE),
    ('suicidal', NULL, 1, TRUE),
    ('kill myself', NULL, 1, TRUE),
    ('seene mein dard', NULL, 1, TRUE),
    ('saans nahi', NULL, 1, TRUE),
    ('सीने में दर्द', NULL, 1, TRUE),
    ('छाती में दर्द', NULL, 1, TRUE),
    ('सांस नहीं', NULL, 1, TRUE),
    ('सांस लेने में', NULL, 1, TRUE),
    ('बेहोश', NULL, 1, TRUE),
    ('दौरा', NULL, 1, TRUE),
    ('आत्महत्या', NULL, 1, TRUE),
    ('ज़हर', NULL, 1, TRUE),
    ('जहर', NULL, 1, TRUE);
