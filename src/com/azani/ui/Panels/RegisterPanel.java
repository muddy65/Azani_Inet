package com.azani.ui.Panels;

import com.azani.dao.InstitutionDAO;
import com.azani.service.BillingManager;
import com.azani.service.PdfExportService;
import com.azani.service.PdfExportService.DetailSection;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ItemEvent;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Builds the institution registration form and its charge preview. */
public class RegisterPanel extends JPanel {
    
    // Shared colors for the registration form.
    private final Color bgApp = new Color(248, 250, 252);         // Slate 50
    private final Color cardSurface = Color.WHITE;                // Clean White
    private final Color textDark = new Color(15, 23, 42);         // Slate 900
    private final Color textMuted = new Color(100, 116, 139);     // Slate 500
    private final Color borderLight = new Color(226, 232, 240);   // Slate 200
    private final Color primaryAccent = new Color(14, 165, 233);  // Sky Blue 500
    private final Color successGreen = new Color(16, 185, 129);   // Emerald 500
    private final Color dangerRed = new Color(220, 53, 69);       // Red 500

    // UI Components
    private JTextField instName, contactName, phoneNumber, contactEmail, pcsField, lanNodesField;
    private JComboBox<String> comboBox, bandwidthBox;
    private JCheckBox requirements;
    private JLabel errorLabel;
    private JTextArea billDisplay;
    private JPanel hardwarePanel; // Hidden when the institution already meets infrastructure requirements.
    
    // Variables to hold calculated costs
    private double currentInstallFee = 0.0;
    private double currentHardwareFee = 0.0;
    private int currentBandwidth = 0;
    private boolean isBillCalculated = false;
    private String calculatedInputSignature;
    private Runnable onDataChanged;

    // Stores the constructor inputs in this new RegisterPanel object.
    public RegisterPanel() {
        setLayout(new BorderLayout());
        setBackground(bgApp); 

        // --- TITLE PANEL ---
        JPanel titlePanel = new JPanel(new BorderLayout());
        titlePanel.setBackground(cardSurface);
        titlePanel.setBorder(BorderFactory.createEmptyBorder(15, 20, 15, 20));
        
        JLabel titleLabel = new JLabel("Registration");
        titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 18));
        titleLabel.setForeground(textDark);
        titlePanel.add(titleLabel, BorderLayout.WEST);

        // --- REGISTRATION FORM ---
        JPanel registrationPanel = new JPanel();
        registrationPanel.setLayout(new BoxLayout(registrationPanel, BoxLayout.Y_AXIS));
        registrationPanel.setBackground(cardSurface);
        
        JPanel cardWrapper = new JPanel(new BorderLayout());
        cardWrapper.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        cardWrapper.setBackground(bgApp);
        cardWrapper.add(registrationPanel, BorderLayout.CENTER);

        JPanel mainContentWrapper = new JPanel(new BorderLayout());
        mainContentWrapper.setBackground(bgApp);
        mainContentWrapper.add(cardWrapper, BorderLayout.NORTH);

        // --- HEADER & ERROR LABEL ---
        JLabel institutionLabel = new JLabel("New Institution Onboarding");
        institutionLabel.setFont(new Font("Segoe UI", Font.BOLD, 22));
        institutionLabel.setForeground(textDark);
        institutionLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 5, 0));
        institutionLabel.setAlignmentX(Component.LEFT_ALIGNMENT); 
        
        errorLabel = new JLabel(" ");
        errorLabel.setForeground(dangerRed);
        errorLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        errorLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 15, 0));
        errorLabel.setAlignmentX(Component.LEFT_ALIGNMENT); 

        JLabel institution = new JLabel("1. INSTITUTION & CONTACT DETAILS");
        institution.setForeground(primaryAccent); 
        institution.setFont(new Font("Segoe UI", Font.BOLD, 13));
        institution.setBorder(BorderFactory.createEmptyBorder(0, 0, 15, 0));
        institution.setAlignmentX(Component.LEFT_ALIGNMENT); 

        registrationPanel.add(institutionLabel);
        registrationPanel.add(errorLabel);
        registrationPanel.add(institution);
        
        // --- SECTION 1: GRID INPUTS ---
        JPanel onboardPanel = new JPanel(new GridLayout(3, 2, 25, 20));
        onboardPanel.setBackground(cardSurface);
        onboardPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 220)); 
        onboardPanel.setAlignmentX(Component.LEFT_ALIGNMENT); 

        instName = new JTextField();
        styleTextField(instName);
        
        String[] instType = {"Select", "Primary School", "Junior School", "Senior School", "College"};
        comboBox = new JComboBox<>(instType);
        styleComboBox(comboBox);
        
        contactName = new JTextField();
        styleTextField(contactName);
        
        phoneNumber = new JTextField();
        styleTextField(phoneNumber);
        
        contactEmail = new JTextField();
        styleTextField(contactEmail);

        onboardPanel.add(createInputGroup("Institution Name", instName));
        onboardPanel.add(createInputGroup("Institution Type", comboBox));
        onboardPanel.add(createInputGroup("Contact Person Name", contactName));
        onboardPanel.add(createInputGroup("Contact Phone", phoneNumber));
        onboardPanel.add(createInputGroup("Contact Email", contactEmail));

        registrationPanel.add(onboardPanel);
        registrationPanel.add(Box.createVerticalStrut(30)); 

        // --- SECTION 2: INFRASTRUCTURE ---
        JLabel services = new JLabel("2. INFRASTRUCTURE & SERVICES");
        services.setForeground(primaryAccent);
        services.setFont(new Font("Segoe UI", Font.BOLD, 13));
        services.setBorder(BorderFactory.createEmptyBorder(0, 0, 15, 0));
        services.setAlignmentX(Component.LEFT_ALIGNMENT); 
        registrationPanel.add(services);

        JPanel infrastructure = new JPanel(new GridLayout(1, 2, 25, 0));
        infrastructure.setBackground(cardSurface);
        infrastructure.setMaximumSize(new Dimension(Integer.MAX_VALUE, 65));
        infrastructure.setAlignmentX(Component.LEFT_ALIGNMENT); 

        String[] bandwidth = {"4 MBPS Ksh 1,200", "10 MBPS Ksh 2,000", "20 MBPS Ksh 3,500", "25 MBPS Ksh 4,000", "50 MBPS Ksh 7,000"};
        bandwidthBox = new JComboBox<>(bandwidth);
        styleComboBox(bandwidthBox);

        requirements = new JCheckBox("Institution meets connectivity requirements (Pays KSh 10k fee)");
        requirements.setBackground(cardSurface);
        requirements.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        requirements.setForeground(textDark);
        requirements.setFocusPainted(false);
        requirements.setCursor(new Cursor(Cursor.HAND_CURSOR));

        infrastructure.add(createInputGroup("Desired Bandwidth", bandwidthBox));
        
        // Wrap checkbox to align properly
        JPanel checkWrapper = new JPanel(new BorderLayout());
        checkWrapper.setBackground(cardSurface);
        checkWrapper.setBorder(BorderFactory.createEmptyBorder(25, 0, 0, 0));
        checkWrapper.add(requirements, BorderLayout.CENTER);
        infrastructure.add(checkWrapper); 
        
        registrationPanel.add(infrastructure);
        registrationPanel.add(Box.createVerticalStrut(20)); 

        // --- HARDWARE SECTION (Dynamic) ---
        hardwarePanel = new JPanel();
        hardwarePanel.setLayout(new BoxLayout(hardwarePanel, BoxLayout.Y_AXIS));
        hardwarePanel.setBackground(bgApp); 
        hardwarePanel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(borderLight, 1),
            BorderFactory.createEmptyBorder(20, 20, 20, 20)
        ));
        hardwarePanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        hardwarePanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 130)); 

        JLabel hardwareLabel = new JLabel("Hardware required (Connectivity requirements not met):");
        hardwareLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        hardwareLabel.setForeground(textDark);
        hardwareLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 15, 0));
        hardwareLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        hardwarePanel.add(hardwareLabel);

        JPanel hardwareGrid = new JPanel(new GridLayout(1, 2, 25, 0));
        hardwareGrid.setBackground(bgApp);
        hardwareGrid.setAlignmentX(Component.LEFT_ALIGNMENT);
        
        pcsField = new JTextField("0");
        styleTextField(pcsField);
        pcsField.setBackground(Color.WHITE);
        
        lanNodesField = new JTextField("0");
        styleTextField(lanNodesField);
        lanNodesField.setBackground(Color.WHITE);
        
        hardwareGrid.add(createInputGroup("Number of PCs (KSh 40,000 each)", pcsField));
        hardwareGrid.add(createInputGroup("LAN Nodes needed (0 or 2–100)", lanNodesField));
        hardwarePanel.add(hardwareGrid);

        registrationPanel.add(hardwarePanel);
        registrationPanel.add(Box.createVerticalStrut(25)); 

        // --- DYNAMIC VISIBILITY LOGIC ---
        requirements.addItemListener(e -> {
            boolean isReady = (e.getStateChange() == ItemEvent.SELECTED);
            hardwarePanel.setVisible(!isReady);
            if (isReady) {
                pcsField.setText("0");
                lanNodesField.setText("0");
            }
            revalidate();
            repaint();
        });
        
        // --- BILL DISPLAY SECTION ---
        billDisplay = new JTextArea(7, 40);
        billDisplay.setEditable(false);
        billDisplay.setBackground(bgApp);
        billDisplay.setForeground(textDark);
        billDisplay.setFont(new Font("Monospaced", Font.PLAIN, 14));
        billDisplay.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(borderLight),
            BorderFactory.createEmptyBorder(15, 15, 15, 15)
        ));
        billDisplay.setText("Click 'Calculate Bill' to preview expected charges here...");
        
        JScrollPane scrollBill = new JScrollPane(billDisplay);
        scrollBill.setAlignmentX(Component.LEFT_ALIGNMENT);
        scrollBill.setMaximumSize(new Dimension(Integer.MAX_VALUE, 160));
        registrationPanel.add(scrollBill);
        registrationPanel.add(Box.createVerticalStrut(25));

        // --- BUTTONS SECTION ---
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 15, 0));
        buttonPanel.setBackground(cardSurface);
        buttonPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        buttonPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 45)); 

        JButton calcBtn = new JButton("Calculate Bill");
        calcBtn.setFont(new Font("Segoe UI", Font.BOLD, 14));
        calcBtn.setPreferredSize(new Dimension(160, 40));
        calcBtn.setBorderPainted(false);
        applyHoverEffect(calcBtn, primaryAccent, new Color(2, 132, 199)); // Slate hover

        JButton exportBtn = new JButton("Export PDF");
        exportBtn.setFont(new Font("Segoe UI", Font.BOLD, 14));
        exportBtn.setPreferredSize(new Dimension(150, 40));
        exportBtn.setBorderPainted(false);
        applyHoverEffect(exportBtn, new Color(51, 65, 85), new Color(30, 41, 59));

        JButton submitBtn = new JButton("Confirm Registration");
        submitBtn.setFont(new Font("Segoe UI", Font.BOLD, 14));
        submitBtn.setPreferredSize(new Dimension(200, 40));
        submitBtn.setBorderPainted(false);
        applyHoverEffect(submitBtn, successGreen, new Color(4, 120, 87)); // Emerald hover

        buttonPanel.add(calcBtn);
        buttonPanel.add(exportBtn);
        buttonPanel.add(submitBtn);
        
        registrationPanel.add(buttonPanel);

        add(titlePanel, BorderLayout.NORTH);
        add(mainContentWrapper, BorderLayout.CENTER); 

        // --- ACTION LISTENERS ---
        calcBtn.addActionListener(e -> {
            if (!validateInputs()) return;
            calculateAndDisplayBill();
            isBillCalculated = true;
        });

        exportBtn.addActionListener(e -> exportPreRegistrationPdf());

        submitBtn.addActionListener(e -> {
            if (!validateInputs()) return;
            
            if (!isBillCalculated || !inputSignature().equals(calculatedInputSignature)) {
                errorLabel.setText("Please calculate the bill again after changing any registration details.");
                return;
            }

            String name = instName.getText().trim().toUpperCase();
            String cEmail = contactEmail.getText().trim().toLowerCase();
            InstitutionDAO dao = new InstitutionDAO();
            
            if (dao.isNameTaken(name)) {
                errorLabel.setText("An institution with this name is already registered!");
                return;
            }
            if (dao.isEmailTaken(cEmail)) {
                errorLabel.setText("The email " + cEmail + " is already used by another client!");
                return;
            }

            String category = comboBox.getSelectedItem().toString();
            String cName = contactName.getText().trim();
            String cPhone = phoneNumber.getText().trim();
            boolean ready = requirements.isSelected();
            int pcCount = ready ? 0 : Integer.parseInt(pcsField.getText().trim());
            int lanNodes = ready ? 0 : Integer.parseInt(lanNodesField.getText().trim());

            boolean success = dao.registerInstitution(name, category, cName, cPhone, cEmail, currentBandwidth, ready, pcCount, lanNodes);

            if (success) {
                JOptionPane.showMessageDialog(this, "Registration successful! Initial fees recorded.");
                clearForm();
                if (onDataChanged != null) onDataChanged.run();
            } else {
                errorLabel.setText("Registration failed. Check database connection.");
            }
        });
    }

    // --- HELPER METHODS ---

    // Applies the shared visual style to this interface component.
    private void styleTextField(JTextField field) {
        field.setBackground(bgApp);
        field.setForeground(textDark);
        field.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        field.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(borderLight, 1),
            BorderFactory.createEmptyBorder(8, 12, 8, 12)
        ));
    }
    
    // Applies the shared visual style to this interface component.
    private void styleComboBox(JComboBox<String> box) {
        box.setBackground(bgApp);
        box.setForeground(textDark);
        box.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        box.setCursor(new Cursor(Cursor.HAND_CURSOR));
    }

    // Applies the shared visual style to this interface component.
    private void applyHoverEffect(JButton btn, Color defaultColor, Color hoverColor) {
        btn.setBackground(defaultColor);
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR)); 
        
        btn.addMouseListener(new java.awt.event.MouseAdapter() {
            // Changes the component appearance while the pointer is over it.
            public void mouseEntered(java.awt.event.MouseEvent evt) {
                btn.setBackground(hoverColor);
            }
            // Restores the component appearance after the pointer leaves it.
            public void mouseExited(java.awt.event.MouseEvent evt) {
                btn.setBackground(defaultColor); 
            }
        });
    }

    // Places a label and its input component together as one form row.
    private JPanel createInputGroup(String labelText, JComponent inputComponent) {
        JPanel group = new JPanel(new BorderLayout(0, 8)); 
        group.setOpaque(false); 
        
        JLabel label = new JLabel(labelText);
        label.setForeground(textMuted); 
        label.setFont(new Font("Segoe UI", Font.BOLD, 12));
        
        inputComponent.setPreferredSize(new Dimension(inputComponent.getPreferredSize().width, 42));

        group.add(label, BorderLayout.NORTH);
        group.add(inputComponent, BorderLayout.CENTER);
        
        return group;
    }
    
    // Checks registration fields and shows a message if an entered value is invalid.
    private boolean validateInputs() {
        errorLabel.setText(" "); 
        
        if (instName.getText().trim().isEmpty() || contactName.getText().trim().isEmpty() || 
            phoneNumber.getText().trim().isEmpty() || contactEmail.getText().trim().isEmpty() || 
            comboBox.getSelectedIndex() == 0) {
            errorLabel.setText("Please fill in all required fields and select an Institution Type.");
            return false;
        }

        if (!com.azani.service.ValidationService.isValidEmail(contactEmail.getText().trim())) {
            errorLabel.setText("Please enter a valid email address.");
            return false;
        }

        if (!com.azani.service.ValidationService.isValidPhoneNumber(phoneNumber.getText().trim())) {
            errorLabel.setText("Phone number must be exactly 10 digits starting with 07 or 01.");
            return false;
        }

        if (!requirements.isSelected()) {
            if (!com.azani.service.ValidationService.isNonNegativeInteger(pcsField.getText())) {
                errorLabel.setText("PC count must be a whole number greater than or equal to zero.");
                return false;
            }
            if (!com.azani.service.ValidationService.isValidLanNodeCount(lanNodesField.getText())) {
                errorLabel.setText("LAN nodes must be 0 or a whole number from 2 to 100.");
                return false;
            }
        }
        
        return true;
    }

    // Builds a string from current form values to detect whether the form has changed.
    private String inputSignature() {
        return instName.getText().trim() + "|" + comboBox.getSelectedIndex() + "|" + contactName.getText().trim()
                + "|" + phoneNumber.getText().trim() + "|" + contactEmail.getText().trim() + "|"
                + bandwidthBox.getSelectedIndex() + "|" + requirements.isSelected() + "|"
                + pcsField.getText().trim() + "|" + lanNodesField.getText().trim();
    }

    // Calculates registration charges and displays the total in the form.
    private void calculateAndDisplayBill() {
        String bwText = bandwidthBox.getSelectedItem().toString();
        currentBandwidth = Integer.parseInt(bwText.split(" ")[0]);
        
        double regFee = BillingManager.REGISTRATION_FEE;
        double monthlyCost = BillingManager.getMonthlyBandwidthCost(currentBandwidth);
        
        currentInstallFee = 0.0;
        currentHardwareFee = 0.0;

        if (requirements.isSelected()) {
            currentInstallFee = BillingManager.INSTALLATION_FEE_READY;
        } else {
            int pcCount = Integer.parseInt(pcsField.getText().trim());
            int lanNodes = Integer.parseInt(lanNodesField.getText().trim());
            currentHardwareFee = BillingManager.calculateHardwareCost(pcCount, lanNodes);
        }

        double totalInitial = regFee + currentInstallFee + currentHardwareFee + monthlyCost;

        StringBuilder bill = new StringBuilder();
        bill.append("--- REGISTRATION BILL PREVIEW ---\n");
        bill.append(String.format("Registration Fee:      KSh %,.2f\n", regFee));
        bill.append(String.format("1st Month Bandwidth:   KSh %,.2f\n", monthlyCost));
        if (currentInstallFee > 0) {
            bill.append(String.format("Installation Fee:      KSh %,.2f\n", currentInstallFee));
        }
        if (currentHardwareFee > 0) {
            bill.append(String.format("PC and LAN Fees:       KSh %,.2f\n", currentHardwareFee));
        }
        bill.append("---------------------------------\n");
        bill.append(String.format("TOTAL DUE TODAY:       KSh %,.2f", totalInitial));
        
        billDisplay.setText(bill.toString());
        calculatedInputSignature = inputSignature();
    }

    /** Exports the entered institution details, infrastructure requirements, and charge breakdown to PDF before registering. */
    private void exportPreRegistrationPdf() {
        if (!validateInputs()) return;
        calculateAndDisplayBill();
        isBillCalculated = true;

        String name = instName.getText().trim().toUpperCase();
        String category = comboBox.getSelectedItem().toString();
        String cName = contactName.getText().trim();
        String cPhone = phoneNumber.getText().trim();
        String cEmail = contactEmail.getText().trim().toLowerCase();
        boolean ready = requirements.isSelected();
        int pcCount = ready ? 0 : Integer.parseInt(pcsField.getText().trim());
        int lanNodes = ready ? 0 : Integer.parseInt(lanNodesField.getText().trim());

        double regFee = BillingManager.REGISTRATION_FEE;
        double monthlyCost = BillingManager.getMonthlyBandwidthCost(currentBandwidth);
        double installFee = ready ? BillingManager.INSTALLATION_FEE_READY : 0.0;
        double pcCost = ready ? 0.0 : BillingManager.calculatePcCost(pcCount);
        double lanCost = ready ? 0.0 : BillingManager.calculateLanCost(lanNodes);
        double totalInitial = regFee + monthlyCost + installFee + pcCost + lanCost;

        Path outputPath = PdfExportService.choosePdfDestination(this, name + "_Requirements");
        if (outputPath == null) return;

        List<DetailSection> sections = new ArrayList<>();
        sections.add(new DetailSection("Institution & Contact Details", List.of(
                new String[]{"Institution Name", name},
                new String[]{"Institution Type", category},
                new String[]{"Contact Person", cName},
                new String[]{"Contact Phone", cPhone},
                new String[]{"Contact Email", cEmail},
                new String[]{"Status", "Pre-Registration Requirements"}
        )));
        sections.add(new DetailSection("Service & Infrastructure Requirements", List.of(
                new String[]{"Desired Bandwidth", currentBandwidth + " Mbps"},
                new String[]{"Connectivity Ready", ready ? "Yes (Meets Requirements)" : "No (Hardware Needed)"},
                new String[]{"PCs Required", String.valueOf(pcCount)},
                new String[]{"LAN Nodes Required", String.valueOf(lanNodes)}
        )));

        String[] headers = {"Requirement Item", "Details", "Amount (KSh)"};
        List<String[]> rows = new ArrayList<>();
        rows.add(new String[]{"Registration Fee", "One-time institution registration", String.format("KSh %,.2f", regFee)});
        rows.add(new String[]{"1st Month Bandwidth", currentBandwidth + " Mbps monthly subscription", String.format("KSh %,.2f", monthlyCost)});
        if (ready) {
            rows.add(new String[]{"Installation Fee", "Site meets connectivity requirements", String.format("KSh %,.2f", installFee)});
        } else {
            rows.add(new String[]{"Computers (PCs)", pcCount + " PC(s) @ KSh 40,000.00 each", String.format("KSh %,.2f", pcCost)});
            rows.add(new String[]{"LAN Nodes", lanNodes + " LAN node(s)", String.format("KSh %,.2f", lanCost)});
        }

        String subtitle = "Pre-Registration Requirements & Cost Summary | " + category;
        String footer = String.format("TOTAL INITIAL AMOUNT DUE: KSh %,.2f", totalInitial);

        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                PdfExportService.exportDetailsAndTableReport(
                        outputPath, name, subtitle, sections, "Initial Requirements & Charges", headers, rows, footer);
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    JOptionPane.showMessageDialog(RegisterPanel.this,
                            "Pre-registration requirements PDF saved to:\n" + outputPath.toAbsolutePath(),
                            "Export Successful", JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(RegisterPanel.this,
                            "Could not export PDF: " + ex.getMessage(),
                            "Export Failed", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    // Resets registration fields and the charge preview for another entry.
    private void clearForm() {
        instName.setText("");
        comboBox.setSelectedIndex(0);
        contactName.setText("");
        phoneNumber.setText("");
        contactEmail.setText("");
        pcsField.setText("0");
        lanNodesField.setText("0");
        requirements.setSelected(false);
        bandwidthBox.setSelectedIndex(0);
        billDisplay.setText("Click 'Calculate Bill' to preview expected charges here...");
        errorLabel.setText(" ");
        isBillCalculated = false;
        calculatedInputSignature = null;
        
        // Reset dynamic panel
        hardwarePanel.setVisible(true);
    }

    // Stores a callback that the parent window can run after account data changes.
    public void setOnDataChanged(Runnable listener) {
        this.onDataChanged = listener;
    }
}
