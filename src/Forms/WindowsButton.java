/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/GUIForms/JPanel.java to edit this template
 */
package Forms;

import SwingComponents.Background;
import java.awt.Cursor;
import java.awt.event.ActionEvent;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;

/**
 *
 * @author Kamogelo
 */
public class WindowsButton extends javax.swing.JPanel {

    /**
     * Creates new form WindowsButton
     */
    public WindowsButton() {
        initComponents();
         setOpaque(false);
        setBorder(new EmptyBorder(6, 6, 6, 6));
        setCursor(new Cursor(Cursor.HAND_CURSOR));
    }

    
public void initEvent(JPanel fram, Background panel) {
  
    cmdExit.addActionListener((ActionEvent ae) -> {
        
        System.exit(0);
    });
    cmdSmall.addActionListener((ActionEvent ae) -> {
        
        javax.swing.JFrame frame = (javax.swing.JFrame) javax.swing.SwingUtilities.getWindowAncestor(fram);
        frame.setState(javax.swing.JFrame.ICONIFIED);
    });
    cmdFull.addActionListener((ActionEvent ae) -> {
       
        javax.swing.JFrame frame = (javax.swing.JFrame) javax.swing.SwingUtilities.getWindowAncestor(fram);
        
        if (frame.getExtendedState() == javax.swing.JFrame.MAXIMIZED_BOTH) {
            panel.setRound(20);
            frame.setExtendedState(javax.swing.JFrame.NORMAL);
        } else {
            panel.setRound(0);
            frame.setExtendedState(javax.swing.JFrame.MAXIMIZED_BOTH);
        }
    });
}
  
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        cmdFull = new Swing.Button();
        cmdSmall = new Swing.Button();
        cmdExit = new Swing.Button();

        setBackground(new java.awt.Color(255, 255, 255));

        cmdFull.setIcon(new javax.swing.ImageIcon(getClass().getResource("/icons/fiber_manual_record_30dp_75FBFD_FILL1_wght400_GRAD0_opsz24.png"))); // NOI18N
        cmdFull.setEffectColor(new java.awt.Color(0, 0, 0));
        cmdFull.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                cmdFullActionPerformed(evt);
            }
        });

        cmdSmall.setIcon(new javax.swing.ImageIcon(getClass().getResource("/icons/fiber_manual_record_30dp_75FB4C_FILL1_wght400_GRAD0_opsz24.png"))); // NOI18N
        cmdSmall.setEffectColor(new java.awt.Color(0, 0, 0));
        cmdSmall.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                cmdSmallActionPerformed(evt);
            }
        });

        cmdExit.setIcon(new javax.swing.ImageIcon(getClass().getResource("/icons/fiber_manual_record_30dp_EA3323_FILL1_wght400_GRAD0_opsz24.png"))); // NOI18N
        cmdExit.setEffectColor(new java.awt.Color(0, 0, 0));
        cmdExit.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                cmdExitActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(cmdSmall, javax.swing.GroupLayout.PREFERRED_SIZE, 22, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(cmdFull, javax.swing.GroupLayout.PREFERRED_SIZE, 24, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(cmdExit, javax.swing.GroupLayout.PREFERRED_SIZE, 24, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(cmdSmall, javax.swing.GroupLayout.PREFERRED_SIZE, 25, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, Short.MAX_VALUE))
            .addComponent(cmdFull, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE)
            .addComponent(cmdExit, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE)
        );
    }// </editor-fold>//GEN-END:initComponents

    private void cmdSmallActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_cmdSmallActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_cmdSmallActionPerformed

    private void cmdFullActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_cmdFullActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_cmdFullActionPerformed

    private void cmdExitActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_cmdExitActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_cmdExitActionPerformed

     /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private Swing.Button cmdExit;
    private Swing.Button cmdFull;
    private Swing.Button cmdSmall;
    // End of variables declaration//GEN-END:variables
}
