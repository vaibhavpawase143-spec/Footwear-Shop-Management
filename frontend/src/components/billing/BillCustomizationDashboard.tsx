import React, { useState, useEffect, useRef } from 'react';
import { 
  Palette, 
  Upload, 
  Printer, 
  RotateCcw, 
  Save, 
  QrCode, 
  Eye, 
  CheckCircle2, 
  AlertCircle, 
  Sliders, 
  Image as ImageIcon,
  Type,
  Layout,
  Download,
  Trash2,
  Sparkles
} from 'lucide-react';
import { billingApi } from '../../api/billing';
import type { BillCustomization, UpdateBillCustomizationRequest } from '../../types/billing';

const COLOR_PRESETS = [
  { name: 'Indigo Accent', hex: '#4F46E5', class: 'bg-indigo-600' },
  { name: 'Royal Blue', hex: '#2563EB', class: 'bg-blue-600' },
  { name: 'Emerald Green', hex: '#059669', class: 'bg-emerald-600' },
  { name: 'Ruby Crimson', hex: '#DC2626', class: 'bg-red-600' },
  { name: 'Dark Slate', hex: '#1E293B', class: 'bg-slate-800' },
  { name: 'Deep Purple', hex: '#7C3AED', class: 'bg-purple-600' },
  { name: 'Amber Gold', hex: '#D97706', class: 'bg-amber-600' }
];

export const BillCustomizationDashboard: React.FC = () => {
  const [customization, setCustomization] = useState<BillCustomization | null>(null);
  const [formData, setFormData] = useState<UpdateBillCustomizationRequest>({});
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [uploadingLogo, setUploadingLogo] = useState(false);
  const [downloadingPdf, setDownloadingPdf] = useState(false);
  const [alertMsg, setAlertMsg] = useState<{ type: 'success' | 'error'; text: string } | null>(null);

  // Active Editor Tab
  const [activeTab, setActiveTab] = useState<'branding' | 'styling' | 'fields' | 'qr' | 'messages' | 'format'>('branding');
  // Live Preview Mode
  const [previewFormat, setPreviewFormat] = useState<'80MM' | '58MM' | 'A4'>('80MM');

  const fileInputRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    loadSettings();
  }, []);

  const loadSettings = async () => {
    try {
      setLoading(true);
      const data = await billingApi.getCustomization();
      setCustomization(data);
      setFormData(data);
      setPreviewFormat(data.defaultPaperSize || '80MM');
    } catch (err: any) {
      console.error('Failed to load bill customization:', err);
      setAlertMsg({ type: 'error', text: 'Failed to load bill customization settings.' });
    } finally {
      setLoading(false);
    }
  };

  const handleFieldChange = <K extends keyof UpdateBillCustomizationRequest>(key: K, value: UpdateBillCustomizationRequest[K]) => {
    setFormData(prev => ({ ...prev, [key]: value }));
  };

  const handleSave = async () => {
    try {
      setSaving(true);
      setAlertMsg(null);
      const updated = await billingApi.updateCustomization(formData);
      setCustomization(updated);
      setFormData(updated);
      setAlertMsg({ type: 'success', text: 'Bill customization template saved successfully!' });
      setTimeout(() => setAlertMsg(null), 4000);
    } catch (err: any) {
      console.error('Failed to save customization:', err);
      setAlertMsg({ type: 'error', text: err.response?.data?.message || 'Failed to save bill template.' });
    } finally {
      setSaving(false);
    }
  };

  const handleReset = async () => {
    if (!window.confirm('Reset bill design back to system defaults? Unsaved changes will be discarded.')) return;
    try {
      setSaving(true);
      setAlertMsg(null);
      const reset = await billingApi.resetToDefault();
      setCustomization(reset);
      setFormData(reset);
      setPreviewFormat(reset.defaultPaperSize || '80MM');
      setAlertMsg({ type: 'success', text: 'Bill design reset to system defaults.' });
      setTimeout(() => setAlertMsg(null), 4000);
    } catch (err: any) {
      console.error('Failed to reset customization:', err);
      setAlertMsg({ type: 'error', text: 'Failed to reset bill customization.' });
    } finally {
      setSaving(false);
    }
  };

  const handleLogoUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;

    if (file.size > 1024 * 1024) {
      setAlertMsg({ type: 'error', text: 'Logo file size exceeds the 1 MB limit.' });
      return;
    }

    try {
      setUploadingLogo(true);
      setAlertMsg(null);
      const res = await billingApi.uploadLogo(file);
      handleFieldChange('logoUrl', res.logoUrl);
      setAlertMsg({ type: 'success', text: 'Logo uploaded and saved successfully!' });
    } catch (err: any) {
      console.error('Logo upload error:', err);
      setAlertMsg({ type: 'error', text: err.response?.data?.message || 'Failed to upload logo image.' });
    } finally {
      setUploadingLogo(false);
    }
  };

  const handleRemoveLogo = () => {
    handleFieldChange('logoUrl', null);
  };

  const handleDownloadSamplePdf = async () => {
    try {
      setDownloadingPdf(true);
      await billingApi.downloadSamplePdf(formData, 'bilingual', 'Sample-Footwear-Invoice.pdf');
    } catch (err) {
      console.error('Failed to download sample PDF:', err);
      setAlertMsg({ type: 'error', text: 'Could not download sample PDF. Please try again.' });
    } finally {
      setDownloadingPdf(false);
    }
  };

  const handleTestPrint = () => {
    window.print();
  };

  // Helper font family for live preview
  const getFontFamily = () => {
    if (formData.fontStyle === 'MONOSPACE') return "'Courier New', Courier, monospace";
    if (formData.fontStyle === 'CLASSIC') return "Georgia, Cambria, 'Times New Roman', serif";
    return "Inter, -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif";
  };

  if (loading) {
    return (
      <div className="p-12 text-center space-y-4">
        <div className="w-12 h-12 border-4 border-indigo-600 border-t-transparent rounded-full animate-spin mx-auto" />
        <h3 className="text-base font-bold text-slate-800">Loading Bill Customization Studio...</h3>
      </div>
    );
  }

  const primaryColor = formData.primaryColor || '#4F46E5';

  return (
    <div className="space-y-6">
      {/* Top Header */}
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-4 pb-4 border-b border-slate-200">
        <div>
          <div className="flex items-center gap-2">
            <Palette className="w-6 h-6 text-indigo-600" />
            <h1 className="text-2xl font-black text-slate-900 tracking-tight">Bill Customization &amp; Print Designer</h1>
            {customization?.updatedAt && (
              <span className="text-xs text-slate-400 font-mono hidden sm:inline">
                Saved: {new Date(customization.updatedAt).toLocaleTimeString()}
              </span>
            )}
          </div>
          <p className="text-sm text-slate-500 mt-1">
            Design professional footwear receipts with custom branding, Marathi / English bilingual notes, field toggles, and live thermal roll / A4 PDF preview.
          </p>
        </div>

        {/* Global Action Buttons */}
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={handleReset}
            disabled={saving}
            className="inline-flex items-center gap-1.5 px-3 py-2 text-xs font-semibold text-slate-600 bg-white border border-slate-300 rounded-xl hover:bg-slate-50 transition-colors shadow-sm"
          >
            <RotateCcw className="w-4 h-4 text-slate-500" />
            Reset Defaults
          </button>
          <button
            type="button"
            onClick={handleDownloadSamplePdf}
            disabled={downloadingPdf}
            className="inline-flex items-center gap-1.5 px-3 py-2 text-xs font-semibold text-indigo-700 bg-indigo-50 border border-indigo-200 rounded-xl hover:bg-indigo-100 transition-colors shadow-sm"
          >
            <Download className="w-4 h-4 text-indigo-600" />
            {downloadingPdf ? 'Exporting...' : 'Sample PDF'}
          </button>
          <button
            type="button"
            onClick={handleSave}
            disabled={saving}
            className="inline-flex items-center gap-1.5 px-5 py-2 text-xs font-bold text-white bg-indigo-600 hover:bg-indigo-700 rounded-xl transition-all shadow-md hover:shadow-indigo-200"
          >
            <Save className="w-4 h-4" />
            {saving ? 'Saving...' : 'Save Template'}
          </button>
        </div>
      </div>

      {/* Alert banner */}
      {alertMsg && (
        <div
          className={`p-4 rounded-xl text-sm flex items-center gap-2 transition-all ${
            alertMsg.type === 'success'
              ? 'bg-emerald-50 border border-emerald-200 text-emerald-800'
              : 'bg-red-50 border border-red-200 text-red-800'
          }`}
        >
          {alertMsg.type === 'success' ? <CheckCircle2 className="w-5 h-5 text-emerald-600" /> : <AlertCircle className="w-5 h-5 text-red-600" />}
          <span className="font-medium">{alertMsg.text}</span>
        </div>
      )}

      {/* Main Studio Grid: Left Configuration Tabs, Right Dynamic Live Preview */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-8">
        
        {/* Left Column: Editor Controls (5 cols) */}
        <div className="lg:col-span-6 space-y-5">
          {/* Studio Navigation Pills */}
          <div className="flex bg-slate-100 p-1.5 rounded-2xl gap-1 overflow-x-auto text-xs font-semibold text-slate-600">
            <button
              type="button"
              onClick={() => setActiveTab('branding')}
              className={`flex-1 py-2 px-3 rounded-xl transition-all flex items-center justify-center gap-1.5 whitespace-nowrap ${
                activeTab === 'branding' ? 'bg-white shadow text-indigo-600 font-bold' : 'hover:text-slate-900'
              }`}
            >
              <ImageIcon className="w-3.5 h-3.5" />
              Branding
            </button>
            <button
              type="button"
              onClick={() => setActiveTab('styling')}
              className={`flex-1 py-2 px-3 rounded-xl transition-all flex items-center justify-center gap-1.5 whitespace-nowrap ${
                activeTab === 'styling' ? 'bg-white shadow text-indigo-600 font-bold' : 'hover:text-slate-900'
              }`}
            >
              <Palette className="w-3.5 h-3.5" />
              Color &amp; Fonts
            </button>
            <button
              type="button"
              onClick={() => setActiveTab('fields')}
              className={`flex-1 py-2 px-3 rounded-xl transition-all flex items-center justify-center gap-1.5 whitespace-nowrap ${
                activeTab === 'fields' ? 'bg-white shadow text-indigo-600 font-bold' : 'hover:text-slate-900'
              }`}
            >
              <Sliders className="w-3.5 h-3.5" />
              Fields
            </button>
            <button
              type="button"
              onClick={() => setActiveTab('qr')}
              className={`flex-1 py-2 px-3 rounded-xl transition-all flex items-center justify-center gap-1.5 whitespace-nowrap ${
                activeTab === 'qr' ? 'bg-white shadow text-indigo-600 font-bold' : 'hover:text-slate-900'
              }`}
            >
              <QrCode className="w-3.5 h-3.5" />
              QR Code
            </button>
            <button
              type="button"
              onClick={() => setActiveTab('messages')}
              className={`flex-1 py-2 px-3 rounded-xl transition-all flex items-center justify-center gap-1.5 whitespace-nowrap ${
                activeTab === 'messages' ? 'bg-white shadow text-indigo-600 font-bold' : 'hover:text-slate-900'
              }`}
            >
              <Type className="w-3.5 h-3.5" />
              Notes
            </button>
            <button
              type="button"
              onClick={() => setActiveTab('format')}
              className={`flex-1 py-2 px-3 rounded-xl transition-all flex items-center justify-center gap-1.5 whitespace-nowrap ${
                activeTab === 'format' ? 'bg-white shadow text-indigo-600 font-bold' : 'hover:text-slate-900'
              }`}
            >
              <Layout className="w-3.5 h-3.5" />
              Format
            </button>
          </div>

          {/* Tab 1: Shop Branding & Logo */}
          {activeTab === 'branding' && (
            <div className="bg-white p-6 rounded-2xl border border-slate-200 shadow-sm space-y-5">
              <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2">
                <ImageIcon className="w-4 h-4 text-indigo-600" />
                Shop Logo &amp; Identity
              </h3>

              {/* Template Name */}
              <div>
                <label className="block text-xs font-bold text-slate-700 uppercase tracking-wide mb-1">
                  Template Name
                </label>
                <input
                  type="text"
                  value={formData.templateName || ''}
                  onChange={e => handleFieldChange('templateName', e.target.value)}
                  placeholder="e.g. Festive Special / Regular Retail"
                  className="w-full text-xs px-3.5 py-2.5 border border-slate-300 rounded-xl focus:ring-2 focus:ring-indigo-500 focus:outline-none"
                />
              </div>

              {/* Logo Upload Box */}
              <div>
                <label className="block text-xs font-bold text-slate-700 uppercase tracking-wide mb-1.5">
                  Store Logo (Max 1 MB &bull; PNG / JPEG / WEBP)
                </label>
                <input
                  type="file"
                  ref={fileInputRef}
                  onChange={handleLogoUpload}
                  accept="image/png,image/jpeg,image/webp"
                  className="hidden"
                />

                {formData.logoUrl ? (
                  <div className="flex items-center gap-4 p-4 border border-slate-200 bg-slate-50/70 rounded-2xl">
                    <img
                      src={formData.logoUrl}
                      alt="Shop Logo"
                      className="w-20 h-20 object-contain bg-white border border-slate-200 rounded-xl p-1"
                    />
                    <div className="flex-1 space-y-1">
                      <p className="text-xs font-bold text-slate-800">Logo active</p>
                      <p className="text-[11px] text-slate-500">Embedded securely as self-contained base64 data URI</p>
                      <div className="flex items-center gap-2 pt-1">
                        <button
                          type="button"
                          onClick={() => fileInputRef.current?.click()}
                          className="text-xs font-semibold text-indigo-600 hover:text-indigo-800"
                        >
                          Change
                        </button>
                        <span className="text-slate-300">&bull;</span>
                        <button
                          type="button"
                          onClick={handleRemoveLogo}
                          className="text-xs font-semibold text-red-600 hover:text-red-800 inline-flex items-center gap-1"
                        >
                          <Trash2 className="w-3 h-3" /> Remove
                        </button>
                      </div>
                    </div>
                  </div>
                ) : (
                  <div
                    onClick={() => fileInputRef.current?.click()}
                    className="border-2 border-dashed border-slate-300 hover:border-indigo-500 rounded-2xl p-6 text-center cursor-pointer bg-slate-50/50 hover:bg-indigo-50/20 transition-all space-y-2"
                  >
                    <Upload className="w-8 h-8 text-slate-400 mx-auto" />
                    <div>
                      <p className="text-xs font-bold text-slate-700">Click to upload shop logo</p>
                      <p className="text-[10px] text-slate-400 mt-0.5">PNG, JPEG or WEBP up to 1 MB</p>
                    </div>
                    {uploadingLogo && <p className="text-xs font-semibold text-indigo-600">Uploading...</p>}
                  </div>
                )}
              </div>

              {/* Logo Position & Size */}
              <div className="grid grid-cols-2 gap-4">
                <div>
                  <label className="block text-xs font-bold text-slate-700 uppercase tracking-wide mb-1">
                    Logo Position
                  </label>
                  <select
                    value={formData.logoPosition || 'CENTER'}
                    onChange={e => handleFieldChange('logoPosition', e.target.value as any)}
                    className="w-full text-xs px-3 py-2 border border-slate-300 rounded-xl focus:ring-2 focus:ring-indigo-500 focus:outline-none"
                  >
                    <option value="LEFT">Left Aligned</option>
                    <option value="CENTER">Centered</option>
                    <option value="RIGHT">Right Aligned</option>
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-bold text-slate-700 uppercase tracking-wide mb-1">
                    Logo Size
                  </label>
                  <select
                    value={formData.logoSize || 'MEDIUM'}
                    onChange={e => handleFieldChange('logoSize', e.target.value as any)}
                    className="w-full text-xs px-3 py-2 border border-slate-300 rounded-xl focus:ring-2 focus:ring-indigo-500 focus:outline-none"
                  >
                    <option value="SMALL">Small (Compact)</option>
                    <option value="MEDIUM">Medium (Recommended)</option>
                    <option value="LARGE">Large (Prominent)</option>
                  </select>
                </div>
              </div>
            </div>
          )}

          {/* Tab 2: Style, Palette & Typography */}
          {activeTab === 'styling' && (
            <div className="bg-white p-6 rounded-2xl border border-slate-200 shadow-sm space-y-5">
              <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2">
                <Palette className="w-4 h-4 text-indigo-600" />
                Color Palette &amp; Typography
              </h3>

              {/* Primary Color Palette */}
              <div>
                <label className="block text-xs font-bold text-slate-700 uppercase tracking-wide mb-2">
                  Brand Theme Color
                </label>
                <div className="flex flex-wrap items-center gap-2 mb-3">
                  {COLOR_PRESETS.map(preset => (
                    <button
                      key={preset.hex}
                      type="button"
                      onClick={() => handleFieldChange('primaryColor', preset.hex)}
                      title={preset.name}
                      className={`w-8 h-8 rounded-full border-2 transition-transform ${
                        formData.primaryColor?.toUpperCase() === preset.hex.toUpperCase()
                          ? 'scale-110 border-slate-900 shadow-md ring-2 ring-indigo-400'
                          : 'border-white hover:scale-105'
                      } ${preset.class}`}
                    />
                  ))}
                </div>
                <div className="flex items-center gap-2">
                  <span className="text-xs text-slate-500">Custom Hex:</span>
                  <input
                    type="text"
                    value={formData.primaryColor || '#4F46E5'}
                    onChange={e => handleFieldChange('primaryColor', e.target.value)}
                    className="w-28 text-xs font-mono uppercase px-3 py-1.5 border border-slate-300 rounded-lg focus:outline-none"
                  />
                  <div
                    className="w-6 h-6 rounded border border-slate-300 shadow-inner"
                    style={{ backgroundColor: formData.primaryColor || '#4F46E5' }}
                  />
                </div>
              </div>

              {/* Font Style */}
              <div className="grid grid-cols-3 gap-2">
                <button
                  type="button"
                  onClick={() => handleFieldChange('fontStyle', 'MODERN')}
                  className={`p-3 rounded-xl border text-center transition-all ${
                    formData.fontStyle === 'MODERN'
                      ? 'border-indigo-600 bg-indigo-50/50 text-indigo-700 font-bold shadow-sm'
                      : 'border-slate-200 text-slate-600 hover:bg-slate-50'
                  }`}
                >
                  <p className="text-xs font-sans">Modern</p>
                  <span className="text-[10px] text-slate-400">Sans-serif</span>
                </button>
                <button
                  type="button"
                  onClick={() => handleFieldChange('fontStyle', 'CLASSIC')}
                  className={`p-3 rounded-xl border text-center transition-all ${
                    formData.fontStyle === 'CLASSIC'
                      ? 'border-indigo-600 bg-indigo-50/50 text-indigo-700 font-bold shadow-sm'
                      : 'border-slate-200 text-slate-600 hover:bg-slate-50'
                  }`}
                >
                  <p className="text-xs font-serif font-bold">Classic</p>
                  <span className="text-[10px] text-slate-400">Serif</span>
                </button>
                <button
                  type="button"
                  onClick={() => handleFieldChange('fontStyle', 'MONOSPACE')}
                  className={`p-3 rounded-xl border text-center transition-all ${
                    formData.fontStyle === 'MONOSPACE'
                      ? 'border-indigo-600 bg-indigo-50/50 text-indigo-700 font-bold shadow-sm'
                      : 'border-slate-200 text-slate-600 hover:bg-slate-50'
                  }`}
                >
                  <p className="text-xs font-mono font-bold">Monospace</p>
                  <span className="text-[10px] text-slate-400">POS Receipt</span>
                </button>
              </div>

              {/* Font Size & Alignment */}
              <div className="grid grid-cols-2 gap-4">
                <div>
                  <label className="block text-xs font-bold text-slate-700 uppercase tracking-wide mb-1">
                    Base Font Size
                  </label>
                  <select
                    value={formData.fontSize || 'MEDIUM'}
                    onChange={e => handleFieldChange('fontSize', e.target.value as any)}
                    className="w-full text-xs px-3 py-2 border border-slate-300 rounded-xl focus:ring-2 focus:ring-indigo-500 focus:outline-none"
                  >
                    <option value="SMALL">Small (Compact Print)</option>
                    <option value="MEDIUM">Medium (Standard)</option>
                    <option value="LARGE">Large (High Legibility)</option>
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-bold text-slate-700 uppercase tracking-wide mb-1">
                    Text Alignment
                  </label>
                  <select
                    value={formData.textAlignment || 'CENTER'}
                    onChange={e => handleFieldChange('textAlignment', e.target.value as any)}
                    className="w-full text-xs px-3 py-2 border border-slate-300 rounded-xl focus:ring-2 focus:ring-indigo-500 focus:outline-none"
                  >
                    <option value="CENTER">Centered Header/Footer</option>
                    <option value="LEFT">Left Aligned</option>
                  </select>
                </div>
              </div>
            </div>
          )}

          {/* Tab 3: Field Visibility Toggles */}
          {activeTab === 'fields' && (
            <div className="bg-white p-6 rounded-2xl border border-slate-200 shadow-sm space-y-4">
              <div>
                <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2">
                  <Sliders className="w-4 h-4 text-indigo-600" />
                  Product Column &amp; Field Configuration
                </h3>
                <p className="text-xs text-slate-500 mt-0.5">
                  Choose which optional footwear details appear on receipts. Mandatory billing fields cannot be hidden.
                </p>
              </div>

              {/* Protected Notice */}
              <div className="p-3 bg-amber-50/70 border border-amber-200 rounded-xl text-[11px] text-amber-800 space-y-0.5">
                <span className="font-bold">Mandatory Retail Info:</span>
                <p>Invoice #, Date, Product Name, Quantity, Unit Price, Grand Total, and Cash/UPI status are legally required and always displayed.</p>
              </div>

              {/* Toggles */}
              <div className="space-y-2.5 pt-1">
                {[
                  { key: 'showBrand', label: 'Footwear Brand Name (e.g. Sparx, Nike)', desc: 'Display brand badge or parentheses' },
                  { key: 'showArticleNumber', label: 'Article Number (e.g. SX-802, AM-90)', desc: 'Prints factory article number' },
                  { key: 'showSku', label: 'SKU Code', desc: 'Display store inventory SKU code' },
                  { key: 'showSize', label: 'Shoe Size (UK/EU/US)', desc: 'Show size designation on line items' },
                  { key: 'showColor', label: 'Shoe Color', desc: 'Show variant color (e.g. Midnight Blue)' },
                  { key: 'showCustomerDetails', label: 'Customer Name & Phone', desc: 'Include customer greeting box' },
                  { key: 'showTaxBreakdown', label: 'GST / Tax Breakdown Row', desc: 'Separate tax breakdown line' },
                  { key: 'showMrp', label: 'Original MRP', desc: 'Display crossed MRP next to selling price' },
                  { key: 'showDiscount', label: 'Discount Amount', desc: 'Display discount savings line' },
                  { key: 'showReturnPolicy', label: 'Return & Exchange Policy', desc: 'Print return terms in receipt footer' }
                ].map(item => (
                  <label
                    key={item.key}
                    className="flex items-center justify-between p-2.5 rounded-xl border border-slate-100 hover:bg-slate-50 transition-colors cursor-pointer"
                  >
                    <div>
                      <p className="text-xs font-semibold text-slate-800">{item.label}</p>
                      <p className="text-[10px] text-slate-400">{item.desc}</p>
                    </div>
                    <input
                      type="checkbox"
                      checked={Boolean((formData as any)[item.key])}
                      onChange={e => handleFieldChange(item.key as any, e.target.checked)}
                      className="w-4 h-4 text-indigo-600 rounded focus:ring-indigo-500 cursor-pointer"
                    />
                  </label>
                ))}
              </div>
            </div>
          )}

          {/* Tab 4: QR Code Customization */}
          {activeTab === 'qr' && (
            <div className="bg-white p-6 rounded-2xl border border-slate-200 shadow-sm space-y-5">
              <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2">
                <QrCode className="w-4 h-4 text-indigo-600" />
                Digital Bill QR Code Settings
              </h3>
              <p className="text-xs text-slate-500">
                Customers scan this QR code to view and download their verified digital bill instantly without logging in. Internal IDs and tokens are protected.
              </p>

              <div className="grid grid-cols-2 gap-4">
                <div>
                  <label className="block text-xs font-bold text-slate-700 uppercase tracking-wide mb-1">
                    QR Position
                  </label>
                  <select
                    value={formData.qrPosition || 'TOP_RIGHT'}
                    onChange={e => handleFieldChange('qrPosition', e.target.value as any)}
                    className="w-full text-xs px-3 py-2 border border-slate-300 rounded-xl focus:ring-2 focus:ring-indigo-500 focus:outline-none"
                  >
                    <option value="TOP_RIGHT">Top Right (Recommended for A4)</option>
                    <option value="BOTTOM_CENTER">Bottom Center (Standard Thermal)</option>
                    <option value="BOTTOM_LEFT">Bottom Left</option>
                    <option value="BOTTOM_RIGHT">Bottom Right</option>
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-bold text-slate-700 uppercase tracking-wide mb-1">
                    QR Size
                  </label>
                  <select
                    value={formData.qrSize || 'MEDIUM'}
                    onChange={e => handleFieldChange('qrSize', e.target.value as any)}
                    className="w-full text-xs px-3 py-2 border border-slate-300 rounded-xl focus:ring-2 focus:ring-indigo-500 focus:outline-none"
                  >
                    <option value="SMALL">Small (Compact 60px)</option>
                    <option value="MEDIUM">Medium (Optimal 90px)</option>
                    <option value="LARGE">Large (120px)</option>
                  </select>
                </div>
              </div>

              <div>
                <label className="block text-xs font-bold text-slate-700 uppercase tracking-wide mb-1">
                  QR Supporting Label (Marathi / English)
                </label>
                <input
                  type="text"
                  value={formData.qrCustomText || ''}
                  onChange={e => handleFieldChange('qrCustomText', e.target.value)}
                  placeholder="e.g. डिजिटल बिलासाठी स्कॅन करा / Scan for digital bill"
                  className="w-full text-xs px-3.5 py-2.5 border border-slate-300 rounded-xl focus:ring-2 focus:ring-indigo-500 focus:outline-none"
                />
              </div>
            </div>
          )}

          {/* Tab 5: Custom Bilingual Messages */}
          {activeTab === 'messages' && (
            <div className="bg-white p-6 rounded-2xl border border-slate-200 shadow-sm space-y-5">
              <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2">
                <Type className="w-4 h-4 text-indigo-600" />
                Custom Marathi &amp; English Notes
              </h3>

              {/* Thank You Note */}
              <div>
                <div className="flex justify-between items-center mb-1">
                  <label className="text-xs font-bold text-slate-700 uppercase tracking-wide">
                    Thank You Message
                  </label>
                  <button
                    type="button"
                    onClick={() => handleFieldChange('thankYouMessage', 'आमच्या दुकानाला भेट दिल्याबद्दल धन्यवाद! परत या! / Thank you for shopping with us! Visit again!')}
                    className="text-[10px] text-indigo-600 hover:underline flex items-center gap-1 font-semibold"
                  >
                    <Sparkles className="w-2.5 h-2.5" /> Marathi Preset
                  </button>
                </div>
                <input
                  type="text"
                  value={formData.thankYouMessage || ''}
                  onChange={e => handleFieldChange('thankYouMessage', e.target.value)}
                  className="w-full text-xs px-3.5 py-2 border border-slate-300 rounded-xl focus:ring-2 focus:ring-indigo-500 focus:outline-none"
                />
              </div>

              {/* Return Policy Text */}
              <div>
                <div className="flex justify-between items-center mb-1">
                  <label className="text-xs font-bold text-slate-700 uppercase tracking-wide">
                    Return &amp; Exchange Policy
                  </label>
                  <button
                    type="button"
                    onClick={() => handleFieldChange('returnPolicyText', 'वस्तू बदलून मिळण्याची मुदत ७ दिवस राहील. मूळ पावती व बॉक्स आवश्यक. / Goods once sold can be exchanged within 7 days with original bill and box.')}
                    className="text-[10px] text-indigo-600 hover:underline flex items-center gap-1 font-semibold"
                  >
                    <Sparkles className="w-2.5 h-2.5" /> Marathi Preset
                  </button>
                </div>
                <textarea
                  rows={2}
                  value={formData.returnPolicyText || ''}
                  onChange={e => handleFieldChange('returnPolicyText', e.target.value)}
                  className="w-full text-xs px-3.5 py-2 border border-slate-300 rounded-xl focus:ring-2 focus:ring-indigo-500 focus:outline-none"
                />
              </div>

              {/* Header Note */}
              <div>
                <label className="block text-xs font-bold text-slate-700 uppercase tracking-wide mb-1">
                  Optional Header Announcement
                </label>
                <input
                  type="text"
                  value={formData.headerMessage || ''}
                  onChange={e => handleFieldChange('headerMessage', e.target.value)}
                  placeholder="e.g. खास सणासुदीची सवलत लागू / Special Festival Discount Applied"
                  className="w-full text-xs px-3.5 py-2 border border-slate-300 rounded-xl focus:ring-2 focus:ring-indigo-500 focus:outline-none"
                />
              </div>

              {/* Footer Note */}
              <div>
                <label className="block text-xs font-bold text-slate-700 uppercase tracking-wide mb-1">
                  Custom Footer Tagline
                </label>
                <input
                  type="text"
                  value={formData.footerMessage || ''}
                  onChange={e => handleFieldChange('footerMessage', e.target.value)}
                  placeholder="e.g. सर्व नामांकित ब्रँड्सचे पादत्राणे एकाच छताखाली उपलब्ध."
                  className="w-full text-xs px-3.5 py-2 border border-slate-300 rounded-xl focus:ring-2 focus:ring-indigo-500 focus:outline-none"
                />
              </div>
            </div>
          )}

          {/* Tab 6: Print Formats & Test Actions */}
          {activeTab === 'format' && (
            <div className="bg-white p-6 rounded-2xl border border-slate-200 shadow-sm space-y-5">
              <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2">
                <Layout className="w-4 h-4 text-indigo-600" />
                Default Print Format &amp; Output
              </h3>

              <div>
                <label className="block text-xs font-bold text-slate-700 uppercase tracking-wide mb-2">
                  Default Hardware Print Format
                </label>
                <div className="grid grid-cols-3 gap-3">
                  <button
                    type="button"
                    onClick={() => {
                      handleFieldChange('defaultPaperSize', '80MM');
                      setPreviewFormat('80MM');
                    }}
                    className={`p-3 rounded-xl border text-center transition-all ${
                      formData.defaultPaperSize === '80MM'
                        ? 'border-indigo-600 bg-indigo-50 text-indigo-700 font-bold shadow-sm'
                        : 'border-slate-200 text-slate-600 hover:bg-slate-50'
                    }`}
                  >
                    <p className="text-xs">80mm Roll</p>
                    <span className="text-[10px] text-slate-400">Standard POS</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      handleFieldChange('defaultPaperSize', '58MM');
                      setPreviewFormat('58MM');
                    }}
                    className={`p-3 rounded-xl border text-center transition-all ${
                      formData.defaultPaperSize === '58MM'
                        ? 'border-indigo-600 bg-indigo-50 text-indigo-700 font-bold shadow-sm'
                        : 'border-slate-200 text-slate-600 hover:bg-slate-50'
                    }`}
                  >
                    <p className="text-xs">58mm Roll</p>
                    <span className="text-[10px] text-slate-400">Compact Thermal</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      handleFieldChange('defaultPaperSize', 'A4');
                      setPreviewFormat('A4');
                    }}
                    className={`p-3 rounded-xl border text-center transition-all ${
                      formData.defaultPaperSize === 'A4'
                        ? 'border-indigo-600 bg-indigo-50 text-indigo-700 font-bold shadow-sm'
                        : 'border-slate-200 text-slate-600 hover:bg-slate-50'
                    }`}
                  >
                    <p className="text-xs">A4 Standard</p>
                    <span className="text-[10px] text-slate-400">Full PDF Invoice</span>
                  </button>
                </div>
              </div>

              <div className="pt-2 border-t border-slate-100 flex items-center justify-between">
                <div>
                  <p className="text-xs font-bold text-slate-800">Hardware Test Print</p>
                  <p className="text-[11px] text-slate-400">Verify print margins on your connected thermal/desktop printer</p>
                </div>
                <button
                  type="button"
                  onClick={handleTestPrint}
                  className="inline-flex items-center gap-1.5 px-3.5 py-2 text-xs font-semibold text-slate-700 bg-slate-100 hover:bg-slate-200 rounded-xl transition-colors"
                >
                  <Printer className="w-4 h-4 text-slate-600" />
                  Print Test
                </button>
              </div>
            </div>
          )}
        </div>

        {/* Right Column: Dynamic Live Preview Panel (6 cols) */}
        <div className="lg:col-span-6 flex flex-col items-center">
          
          {/* Top Live Format Switcher */}
          <div className="w-full flex items-center justify-between mb-3 px-2">
            <div className="flex items-center gap-2">
              <Eye className="w-4 h-4 text-indigo-600" />
              <span className="text-xs font-bold text-slate-700 uppercase tracking-wide">
                Live Studio Preview
              </span>
            </div>
            
            <div className="flex bg-slate-200 p-0.5 rounded-xl text-xs font-medium">
              <button
                type="button"
                onClick={() => setPreviewFormat('80MM')}
                className={`px-3 py-1 rounded-lg transition-all ${
                  previewFormat === '80MM' ? 'bg-white shadow text-indigo-700 font-bold' : 'text-slate-600'
                }`}
              >
                80mm Roll
              </button>
              <button
                type="button"
                onClick={() => setPreviewFormat('58MM')}
                className={`px-3 py-1 rounded-lg transition-all ${
                  previewFormat === '58MM' ? 'bg-white shadow text-indigo-700 font-bold' : 'text-slate-600'
                }`}
              >
                58mm Roll
              </button>
              <button
                type="button"
                onClick={() => setPreviewFormat('A4')}
                className={`px-3 py-1 rounded-lg transition-all ${
                  previewFormat === 'A4' ? 'bg-white shadow text-indigo-700 font-bold' : 'text-slate-600'
                }`}
              >
                A4 PDF
              </button>
            </div>
          </div>

          {/* Thermal / A4 Paper Simulation Container */}
          <div className="w-full flex justify-center bg-slate-200/60 p-6 rounded-3xl border border-slate-300/80 shadow-inner overflow-x-auto min-h-[620px]">
            
            {/* 1. Thermal Roll Simulation (80mm & 58mm) */}
            {previewFormat !== 'A4' ? (
              <div
                className={`bg-white shadow-xl border border-slate-300 p-5 rounded-lg transition-all text-xs text-slate-800 ${
                  previewFormat === '58MM' ? 'w-[310px]' : 'w-[390px]'
                }`}
                style={{ fontFamily: getFontFamily() }}
              >
                {/* Store Header */}
                <div
                  className={`pb-3 border-b border-dashed border-slate-300 ${
                    formData.textAlignment === 'LEFT' ? 'text-left' : 'text-center'
                  }`}
                >
                  {/* Optional Logo */}
                  {formData.logoUrl && (
                    <div
                      className={`mb-2 flex ${
                        formData.logoPosition === 'LEFT' ? 'justify-start' : (formData.logoPosition === 'RIGHT' ? 'justify-end' : 'justify-center')
                      }`}
                    >
                      <img
                        src={formData.logoUrl}
                        alt="Logo"
                        className={`object-contain ${
                          formData.logoSize === 'SMALL' ? 'h-8' : (formData.logoSize === 'LARGE' ? 'h-16' : 'h-11')
                        }`}
                      />
                    </div>
                  )}

                  <h2
                    className="text-sm font-black uppercase tracking-wider"
                    style={{ color: primaryColor }}
                  >
                    SHREE RAM FOOTWEAR
                  </h2>
                  <p className="text-[10px] text-slate-600 mt-0.5">
                    Shop #12, MG Road, Shivaji Nagar, Pune 411005
                  </p>
                  <p className="text-[10px] text-slate-600">दूरध्वनी / Tel: +91 98220 12345</p>
                  <p className="text-[10px] text-slate-700 font-bold mt-0.5">GSTIN: 27AAAPL1234C1ZV</p>
                  
                  {formData.headerMessage && (
                    <p className="text-[9px] text-slate-500 italic mt-1">{formData.headerMessage}</p>
                  )}
                </div>

                {/* Meta details */}
                <div className="py-2.5 border-b border-dashed border-slate-300 space-y-0.5 text-[10px]">
                  <div className="flex justify-between">
                    <span className="text-slate-500">पावती क्र. / Invoice:</span>
                    <span className="font-bold text-slate-900">INV-2026-SAMPLE</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-slate-500">दिनांक / Date:</span>
                    <span>16-Nov-2026 15:30</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-slate-500">Cashier:</span>
                    <span>Rahul (Counter 1)</span>
                  </div>
                  {formData.showCustomerDetails && (
                    <div className="flex justify-between">
                      <span className="text-slate-500">ग्राहक / Customer:</span>
                      <span className="font-semibold">Suresh Jadhav (+91 98765 43210)</span>
                    </div>
                  )}
                </div>

                {/* Line Items */}
                <div className="py-2.5 border-b border-dashed border-slate-300 space-y-2">
                  <div className="flex justify-between font-bold border-b border-slate-200 pb-1 text-[9px] uppercase tracking-wider">
                    <span className="w-1/2">वस्तू / Item</span>
                    <span className="w-1/6 text-center">नग / Qty</span>
                    <span className="w-1/6 text-right">दर / Rate</span>
                    <span className="w-1/6 text-right">एकूण / Total</span>
                  </div>

                  {/* Sample Item 1 */}
                  <div>
                    <div className="flex justify-between font-semibold text-slate-900 text-[11px]">
                      <span className="w-1/2 truncate pr-1">Air Cushion Runner</span>
                      <span className="w-1/6 text-center">1</span>
                      <span className="w-1/6 text-right">2,199.00</span>
                      <span className="w-1/6 text-right font-bold">1,999.00</span>
                    </div>
                    <div className="text-[9px] text-slate-500 pl-0.5">
                      {formData.showBrand && <span className="font-medium text-slate-700">Sparx &bull; </span>}
                      {formData.showArticleNumber && <span>Art: SX-802 &bull; </span>}
                      {formData.showSize && <span>Size: UK 9 &bull; </span>}
                      {formData.showColor && <span>Midnight Blue </span>}
                      {formData.showSku && <span>&bull; SKU: SPX-BLU-09</span>}
                      {formData.showDiscount && <span className="text-emerald-700"> &bull; Disc: -₹200.00</span>}
                    </div>
                  </div>

                  {/* Sample Item 2 */}
                  <div>
                    <div className="flex justify-between font-semibold text-slate-900 text-[11px]">
                      <span className="w-1/2 truncate pr-1">Leather Oxford Formal</span>
                      <span className="w-1/6 text-center">1</span>
                      <span className="w-1/6 text-right">1,300.00</span>
                      <span className="w-1/6 text-right font-bold">1,150.00</span>
                    </div>
                    <div className="text-[9px] text-slate-500 pl-0.5">
                      {formData.showBrand && <span className="font-medium text-slate-700">Red Chief &bull; </span>}
                      {formData.showArticleNumber && <span>Art: RC-401 &bull; </span>}
                      {formData.showSize && <span>Size: UK 8 &bull; </span>}
                      {formData.showColor && <span>Tan Brown </span>}
                      {formData.showSku && <span>&bull; SKU: RC-TAN-08</span>}
                      {formData.showDiscount && <span className="text-emerald-700"> &bull; Disc: -₹150.00</span>}
                    </div>
                  </div>
                </div>

                {/* Financial Summary */}
                <div className="py-2.5 border-b border-dashed border-slate-300 space-y-1 text-[10px]">
                  <div className="flex justify-between">
                    <span>एकूण किंमत / Subtotal:</span>
                    <span>₹3,499.00</span>
                  </div>
                  {formData.showDiscount && (
                    <div className="flex justify-between text-emerald-700">
                      <span>सवलत / Discount:</span>
                      <span>-₹350.00</span>
                    </div>
                  )}
                  {formData.showTaxBreakdown && (
                    <div className="flex justify-between text-slate-600">
                      <span>जीएसटी / GST (5%):</span>
                      <span>+₹157.45</span>
                    </div>
                  )}
                  <div
                    className="flex justify-between text-xs font-black border-t border-slate-300 pt-1.5 mt-1"
                    style={{ color: primaryColor }}
                  >
                    <span>एकूण देय रक्कम / GRAND TOTAL:</span>
                    <span>₹3,306.45</span>
                  </div>
                </div>

                {/* Payment Breakdown */}
                <div className="py-2.5 border-b border-dashed border-slate-300 space-y-0.5 text-[10px]">
                  <div className="font-bold text-slate-700">पेमेंट माहिती / Payment Method:</div>
                  <div className="flex justify-between">
                    <span>UPI / QR Payment (Ref: UPI/2026/09876543)</span>
                    <span className="font-bold">₹3,306.45</span>
                  </div>
                </div>

                {/* QR Code in Thermal Roll */}
                <div className="py-3 flex flex-col items-center justify-center text-center">
                  <div className="p-1.5 bg-white border border-slate-200 rounded-lg shadow-sm">
                    <QrCode
                      className={`text-slate-800 ${
                        formData.qrSize === 'SMALL' ? 'w-12 h-12' : (formData.qrSize === 'LARGE' ? 'w-24 h-24' : 'w-18 h-18')
                      }`}
                    />
                  </div>
                  <p className="text-[8px] text-slate-500 mt-1 max-w-[200px]">
                    {formData.qrCustomText || 'डिजिटल बिलासाठी स्कॅन करा / Scan for digital bill'}
                  </p>
                </div>

                {/* Footer Messages */}
                <div
                  className={`pt-2 space-y-1 text-[9px] text-slate-600 ${
                    formData.textAlignment === 'LEFT' ? 'text-left' : 'text-center'
                  }`}
                >
                  {formData.thankYouMessage && (
                    <p className="font-bold text-slate-800">{formData.thankYouMessage}</p>
                  )}
                  {formData.showReturnPolicy && formData.returnPolicyText && (
                    <p className="text-slate-500 italic">{formData.returnPolicyText}</p>
                  )}
                  {formData.footerMessage && (
                    <p className="text-slate-400 text-[8px]">{formData.footerMessage}</p>
                  )}
                  <p className="text-[8px] text-slate-400 pt-1">*** Powered by Footwear Shop SaaS ***</p>
                </div>
              </div>
            ) : (
              /* 2. A4 PDF Invoice Simulation */
              <div
                className="bg-white shadow-2xl border border-slate-300 p-8 rounded-lg w-full max-w-2xl text-xs text-slate-800 transition-all space-y-5"
                style={{ fontFamily: getFontFamily() }}
              >
                {/* A4 Top Header */}
                <div className="flex items-start justify-between pb-4 border-b-2" style={{ borderColor: primaryColor }}>
                  <div className="space-y-1">
                    {formData.logoUrl && (
                      <img
                        src={formData.logoUrl}
                        alt="Logo"
                        className={`object-contain mb-2 ${
                          formData.logoSize === 'SMALL' ? 'h-8' : (formData.logoSize === 'LARGE' ? 'h-16' : 'h-12')
                        }`}
                      />
                    )}
                    <h1 className="text-lg font-black tracking-tight" style={{ color: primaryColor }}>
                      SHREE RAM FOOTWEAR
                    </h1>
                    <p className="text-[11px] text-slate-600">Shop #12, MG Road, Shivaji Nagar, Pune, Maharashtra 411005</p>
                    <p className="text-[11px] text-slate-600">दूरध्वनी / Tel: +91 98220 12345 &bull; contact@shreeramfootwear.in</p>
                    <p className="text-[11px] text-slate-800 font-bold">GSTIN: 27AAAPL1234C1ZV</p>
                  </div>

                  <div className="text-right space-y-0.5">
                    <h2 className="text-base font-black tracking-wider uppercase" style={{ color: primaryColor }}>
                      कर पावती / TAX INVOICE
                    </h2>
                    <p className="font-bold text-slate-900 text-xs">पावती क्र. / Inv #: INV-2026-SAMPLE</p>
                    <p className="text-slate-500 text-[11px]">दिनांक / Date: 16-Nov-2026 15:30</p>
                  </div>
                </div>

                {/* Customer & QR Row */}
                <div className="grid grid-cols-12 gap-4">
                  {formData.showCustomerDetails && (
                    <div className="col-span-8 p-3.5 bg-slate-50/80 border border-slate-200 rounded-xl space-y-1">
                      <p className="text-[11px] font-bold text-slate-600 uppercase">ग्राहक तपशील / Customer Details:</p>
                      <p className="text-xs font-bold text-slate-900">नाव / Name: Suresh Jadhav</p>
                      <p className="text-[11px] text-slate-600 tabular-nums">मोबाईल / Phone: +91 98765 43210</p>
                    </div>
                  )}
                  <div className={`${formData.showCustomerDetails ? 'col-span-4' : 'col-span-12'} p-2.5 bg-slate-50/80 border border-slate-200 rounded-xl flex flex-col items-center justify-center text-center`}>
                    <QrCode className="w-14 h-14 text-slate-800" />
                    <span className="text-[8px] text-slate-500 mt-1">
                      {formData.qrCustomText || 'Scan for digital bill'}
                    </span>
                  </div>
                </div>

                {formData.headerMessage && (
                  <p className="text-[11px] font-medium text-center py-1.5 px-3 rounded-lg bg-slate-50 border border-slate-200 text-slate-700">
                    {formData.headerMessage}
                  </p>
                )}

                {/* Line Items Table */}
                <div className="rounded-xl overflow-hidden border border-slate-200">
                  <table className="w-full text-left">
                    <thead style={{ backgroundColor: primaryColor }} className="text-white text-[10px] uppercase font-bold">
                      <tr>
                        <th className="py-2 px-3 text-center w-8">#</th>
                        <th className="py-2 px-3">तपशील / Description</th>
                        <th className="py-2 px-3 text-center">आकार/रंग / Size/Color</th>
                        <th className="py-2 px-3 text-center">नग / Qty</th>
                        <th className="py-2 px-3 text-right">दर / Rate</th>
                        <th className="py-2 px-3 text-right">सवलत / Disc</th>
                        <th className="py-2 px-3 text-right">एकूण / Total</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100 text-[11px]">
                      <tr className="hover:bg-slate-50">
                        <td className="py-2.5 px-3 text-center text-slate-500">1</td>
                        <td className="py-2.5 px-3">
                          <span className="font-bold text-slate-900">Air Cushion Pro Running Shoes</span>
                          {formData.showBrand && <span className="text-slate-600"> (Sparx)</span>}
                          {formData.showArticleNumber && <p className="text-[9px] text-slate-500">Art: SX-RUN-802</p>}
                        </td>
                        <td className="py-2.5 px-3 text-center">UK 9 / Midnight Blue</td>
                        <td className="py-2.5 px-3 text-center">1</td>
                        <td className="py-2.5 px-3 text-right">₹2,199.00</td>
                        <td className="py-2.5 px-3 text-right text-emerald-700">-₹200.00</td>
                        <td className="py-2.5 px-3 text-right font-bold">₹1,999.00</td>
                      </tr>
                      <tr className="hover:bg-slate-50">
                        <td className="py-2.5 px-3 text-center text-slate-500">2</td>
                        <td className="py-2.5 px-3">
                          <span className="font-bold text-slate-900">Handcrafted Leather Oxford Formal</span>
                          {formData.showBrand && <span className="text-slate-600"> (Red Chief)</span>}
                          {formData.showArticleNumber && <p className="text-[9px] text-slate-500">Art: RC-OXF-401</p>}
                        </td>
                        <td className="py-2.5 px-3 text-center">UK 8 / Tan Brown</td>
                        <td className="py-2.5 px-3 text-center">1</td>
                        <td className="py-2.5 px-3 text-right">₹1,300.00</td>
                        <td className="py-2.5 px-3 text-right text-emerald-700">-₹150.00</td>
                        <td className="py-2.5 px-3 text-right font-bold">₹1,150.00</td>
                      </tr>
                    </tbody>
                  </table>
                </div>

                {/* Bottom Financial & Payment Summary */}
                <div className="grid grid-cols-12 gap-6 pt-2">
                  <div className="col-span-7 space-y-2">
                    <p className="text-[11px] font-bold text-slate-700">पेमेंट माहिती / Payment Method:</p>
                    <p className="text-[11px] text-slate-600">&bull; UPI: ₹3,306.45 (Ref: UPI/2026/09876543)</p>
                    
                    {formData.thankYouMessage && (
                      <p className="text-xs font-bold text-slate-800 pt-2">{formData.thankYouMessage}</p>
                    )}
                    {formData.showReturnPolicy && formData.returnPolicyText && (
                      <p className="text-[10px] text-slate-500 italic">{formData.returnPolicyText}</p>
                    )}
                  </div>

                  <div className="col-span-5 space-y-1.5 text-right text-xs tabular-nums">
                    <div className="flex justify-between">
                      <span className="text-slate-500">एकूण किंमत / Subtotal:</span>
                      <span>₹3,499.00</span>
                    </div>
                    {formData.showDiscount && (
                      <div className="flex justify-between text-emerald-700">
                        <span>सवलत / Discount:</span>
                        <span>-₹350.00</span>
                      </div>
                    )}
                    {formData.showTaxBreakdown && (
                      <>
                        <div className="flex justify-between text-slate-600">
                          <span>CGST (2.5%):</span>
                          <span>+₹78.73</span>
                        </div>
                        <div className="flex justify-between text-slate-600">
                          <span>SGST (2.5%):</span>
                          <span>+₹78.72</span>
                        </div>
                      </>
                    )}
                    <div
                      className="flex justify-between text-sm font-black border-t-2 pt-2"
                      style={{ color: primaryColor, borderColor: primaryColor }}
                    >
                      <span>GRAND TOTAL:</span>
                      <span>₹3,306.45</span>
                    </div>
                  </div>
                </div>

                {/* A4 Footer notes */}
                <div className="pt-4 border-t border-slate-200 text-center text-[10px] text-slate-400">
                  {formData.footerMessage && <p className="mb-0.5">{formData.footerMessage}</p>}
                  <p>*** Powered by Footwear Shop Management SaaS &bull; Official Computer Generated Tax Invoice ***</p>
                </div>
              </div>
            )}
          </div>
        </div>

      </div>
    </div>
  );
};
