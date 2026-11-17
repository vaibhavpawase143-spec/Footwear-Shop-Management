import React, { useState } from 'react';
import { GstSettingsModal } from './GstSettingsModal';
import { GstRateManager } from './GstRateManager';
import { GstInvoiceList } from './GstInvoiceList';
import { GstCreditDebitNotes } from './GstCreditDebitNotes';
import { PurchaseGstManager } from './PurchaseGstManager';
import { GstReportsDashboard } from './GstReportsDashboard';

type GstSubTab = 'invoices' | 'notes' | 'purchases' | 'rates' | 'reports';

export const GstManagementTab: React.FC = () => {
  const [activeTab, setActiveTab] = useState<GstSubTab>('invoices');
  const [showSettingsModal, setShowSettingsModal] = useState(false);

  return (
    <div className="space-y-6">
      {/* Header bar */}
      <div className="flex flex-col sm:flex-row justify-between items-start sm:items-center bg-white p-4 rounded-lg shadow-sm border border-gray-200 gap-4">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">GST Compliance & Invoicing</h1>
          <p className="text-sm text-gray-500">
            Automated statutory compliance, gapless sequence invoices, Chapter 64 footwear rates, ITC tracking & GSTR exports.
          </p>
        </div>
        <button
          onClick={() => setShowSettingsModal(true)}
          className="px-4 py-2 border border-gray-300 rounded-md shadow-sm text-sm font-medium text-gray-700 bg-white hover:bg-gray-50 flex items-center gap-2"
        >
          <span className="text-base">⚙️</span>
          <span>Shop GST Settings</span>
        </button>
      </div>

      {/* Navigation tabs */}
      <div className="border-b border-gray-200">
        <nav className="-mb-px flex space-x-8" aria-label="Tabs">
          <button
            onClick={() => setActiveTab('invoices')}
            className={`whitespace-nowrap py-3 px-1 border-b-2 font-medium text-sm transition-colors ${
              activeTab === 'invoices'
                ? 'border-blue-600 text-blue-600'
                : 'border-transparent text-gray-500 hover:text-gray-700 hover:border-gray-300'
            }`}
          >
            Invoices
          </button>

          <button
            onClick={() => setActiveTab('notes')}
            className={`whitespace-nowrap py-3 px-1 border-b-2 font-medium text-sm transition-colors ${
              activeTab === 'notes'
                ? 'border-blue-600 text-blue-600'
                : 'border-transparent text-gray-500 hover:text-gray-700 hover:border-gray-300'
            }`}
          >
            Credit / Debit Notes
          </button>

          <button
            onClick={() => setActiveTab('purchases')}
            className={`whitespace-nowrap py-3 px-1 border-b-2 font-medium text-sm transition-colors ${
              activeTab === 'purchases'
                ? 'border-blue-600 text-blue-600'
                : 'border-transparent text-gray-500 hover:text-gray-700 hover:border-gray-300'
            }`}
          >
            Purchases & ITC
          </button>

          <button
            onClick={() => setActiveTab('rates')}
            className={`whitespace-nowrap py-3 px-1 border-b-2 font-medium text-sm transition-colors ${
              activeTab === 'rates'
                ? 'border-blue-600 text-blue-600'
                : 'border-transparent text-gray-500 hover:text-gray-700 hover:border-gray-300'
            }`}
          >
            GST Rates & HSN
          </button>

          <button
            onClick={() => setActiveTab('reports')}
            className={`whitespace-nowrap py-3 px-1 border-b-2 font-medium text-sm transition-colors ${
              activeTab === 'reports'
                ? 'border-blue-600 text-blue-600'
                : 'border-transparent text-gray-500 hover:text-gray-700 hover:border-gray-300'
            }`}
          >
            Reports & GSTR Export
          </button>
        </nav>
      </div>

      {/* Tab Panels */}
      <div className="mt-4">
        {activeTab === 'invoices' && <GstInvoiceList />}
        {activeTab === 'notes' && <GstCreditDebitNotes />}
        {activeTab === 'purchases' && <PurchaseGstManager />}
        {activeTab === 'rates' && <GstRateManager />}
        {activeTab === 'reports' && <GstReportsDashboard />}
      </div>

      {/* Settings Modal */}
      <GstSettingsModal
        isOpen={showSettingsModal}
        onClose={() => setShowSettingsModal(false)}
      />
    </div>
  );
};
