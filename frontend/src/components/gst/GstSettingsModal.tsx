import { useState, useEffect } from 'react';
import { Button } from '@/components/ui/button';
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card';
import { Badge } from '@/components/ui/badge';
import { gstApi } from '@/api/gst';
import type { ShopGstSetting, UpdateGstSettingRequest } from '@/types/gst';
import { CheckCircle2, AlertCircle, Building2, X } from 'lucide-react';

interface Props {
  isOpen?: boolean;
  onClose?: () => void;
  onSaved?: () => void;
}

export function GstSettingsModal({ isOpen, onClose, onSaved }: Props) {
  const [settings, setSettings] = useState<ShopGstSetting | null>(null);
  const [loading, setLoading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [msg, setMsg] = useState<{ text: string; type: 'success' | 'error' } | null>(null);

  const [form, setForm] = useState<UpdateGstSettingRequest>({
    gstRegistrationType: 'UNREGISTERED',
    gstin: '',
    legalBusinessName: '',
    tradeName: '',
    registeredAddress: '',
    stateCode: '27',
    stateName: 'Maharashtra',
    defaultCalculationMode: 'EXCLUSIVE',
    isCompositionScheme: false,
    compositionRate: 1.0,
    isEnabled: false,
  });

  useEffect(() => {
    loadSettings();
  }, []);

  const loadSettings = async () => {
    setLoading(true);
    try {
      const data = await gstApi.getSettings();
      setSettings(data);
      setForm({
        gstRegistrationType: data.gstRegistrationType,
        gstin: data.gstin || '',
        legalBusinessName: data.legalBusinessName || '',
        tradeName: data.tradeName || '',
        registeredAddress: data.registeredAddress || '',
        stateCode: data.stateCode || '27',
        stateName: data.stateName || 'Maharashtra',
        defaultCalculationMode: data.defaultCalculationMode || 'EXCLUSIVE',
        isCompositionScheme: data.isCompositionScheme || false,
        compositionRate: data.compositionRate || 1.0,
        isEnabled: data.isEnabled ?? (data.gstRegistrationType !== 'UNREGISTERED'),
      });
    } catch (e: any) {
      setMsg({ text: 'Failed to load GST settings: ' + (e.response?.data?.message || e.message), type: 'error' });
    } finally {
      setLoading(false);
    }
  };

  const handleGstinChange = (value: string) => {
    const clean = value.toUpperCase().trim();
    let stateCode = form.stateCode;
    let stateName = form.stateName;

    if (clean.length >= 2) {
      const code = clean.substring(0, 2);
      stateCode = code;
      const stateMap: Record<string, string> = {
        '27': 'Maharashtra',
        '24': 'Gujarat',
        '07': 'Delhi',
        '29': 'Karnataka',
        '33': 'Tamil Nadu',
        '09': 'Uttar Pradesh',
        '19': 'West Bengal',
        '08': 'Rajasthan',
      };
      if (stateMap[code]) {
        stateName = stateMap[code];
      }
    }

    setForm((prev) => ({
      ...prev,
      gstin: clean,
      stateCode,
      stateName,
    }));
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    setMsg(null);
    try {
      const updated = await gstApi.updateSettings(form);
      setSettings(updated);
      setMsg({ text: 'GST Settings saved successfully!', type: 'success' });
      if (onSaved) onSaved();
    } catch (e: any) {
      setMsg({ text: 'Failed to save settings: ' + (e.response?.data?.message || e.message), type: 'error' });
    } finally {
      setSaving(false);
    }
  };

  if (loading) {
    return <div className="p-8 text-center text-slate-500">Loading GST settings...</div>;
  }

  if (isOpen === false) return null;

  const content = (
    <div className={isOpen ? "max-h-[90vh] overflow-y-auto" : "space-y-6"}>
      <Card>
        <CardHeader>
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-3">
              <Building2 className="w-6 h-6 text-indigo-600" />
              <div>
                <CardTitle>Shop GST Profile & Registration</CardTitle>
                <CardDescription>
                  Configure registration type, 15-digit GSTIN, and tax computation defaults {settings?.gstin ? `(${settings.gstin})` : ''}
                </CardDescription>
              </div>
            </div>
            <div className="flex items-center gap-2">
              <Badge
                variant={
                  form.gstRegistrationType === 'REGULAR'
                    ? 'default'
                    : form.gstRegistrationType === 'COMPOSITION'
                    ? 'secondary'
                    : 'outline'
                }
                className="text-sm px-3 py-1 font-semibold"
              >
                {form.gstRegistrationType}
              </Badge>
              {onClose && (
                <button type="button" onClick={onClose} className="p-1 rounded-md text-gray-400 hover:text-gray-600">
                  <X className="w-5 h-5" />
                </button>
              )}
            </div>
          </div>
        </CardHeader>
        <CardContent>
          {loading ? (
            <div className="py-12 text-center text-slate-500">Loading shop GST configuration...</div>
          ) : (
            <>
              {msg && (
                <div
                  className={`p-4 mb-6 rounded-lg text-sm flex items-center gap-2 ${
                    msg.type === 'success' ? 'bg-emerald-50 text-emerald-800 border border-emerald-200' : 'bg-rose-50 text-rose-800 border border-rose-200'
                  }`}
                >
                  {msg.type === 'success' ? <CheckCircle2 className="w-5 h-5 text-emerald-600" /> : <AlertCircle className="w-5 h-5 text-rose-600" />}
                  {msg.text}
                </div>
              )}

              <form onSubmit={handleSubmit} className="space-y-5">
            <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
              <div>
                <label className="block text-sm font-medium text-slate-700 mb-1">GST Registration Type *</label>
                <select
                  value={form.gstRegistrationType}
                  onChange={(e) =>
                    setForm((prev) => ({
                      ...prev,
                      gstRegistrationType: e.target.value as any,
                      isCompositionScheme: e.target.value === 'COMPOSITION',
                      isEnabled: e.target.value !== 'UNREGISTERED',
                    }))
                  }
                  className="w-full px-3 py-2 border rounded-md shadow-sm focus:ring-indigo-500 focus:border-indigo-500"
                >
                  <option value="UNREGISTERED">GST Unregistered (Non-GST Invoices)</option>
                  <option value="REGULAR">GST Registered - Regular (Tax Invoice, Full ITC)</option>
                  <option value="COMPOSITION">Composition Scheme (Bill of Supply, No ITC)</option>
                </select>
                <p className="text-xs text-slate-500 mt-1">
                  Invoices are generated automatically: Regular = Tax Invoice, Composition = Bill of Supply, Unregistered = Non-GST Invoice.
                </p>
              </div>

              {form.gstRegistrationType !== 'UNREGISTERED' && (
                <div>
                  <label className="block text-sm font-medium text-slate-700 mb-1">15-Digit GSTIN *</label>
                  <input
                    type="text"
                    maxLength={15}
                    value={form.gstin}
                    onChange={(e) => handleGstinChange(e.target.value)}
                    placeholder="e.g. 27ABCDE1234F1Z5"
                    className="w-full px-3 py-2 border rounded-md shadow-sm uppercase font-mono tracking-wider focus:ring-indigo-500 focus:border-indigo-500"
                    required={true}
                  />
                  <p className="text-xs text-slate-500 mt-1">State code is automatically derived from the first two digits.</p>
                </div>
              )}
            </div>

            <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
              <div>
                <label className="block text-sm font-medium text-slate-700 mb-1">Legal Business Name</label>
                <input
                  type="text"
                  value={form.legalBusinessName || ''}
                  onChange={(e) => setForm((prev) => ({ ...prev, legalBusinessName: e.target.value }))}
                  placeholder="e.g. Apex Footwear Private Limited"
                  className="w-full px-3 py-2 border rounded-md shadow-sm focus:ring-indigo-500 focus:border-indigo-500"
                />
              </div>

              <div>
                <label className="block text-sm font-medium text-slate-700 mb-1">Trade / Brand Name</label>
                <input
                  type="text"
                  value={form.tradeName || ''}
                  onChange={(e) => setForm((prev) => ({ ...prev, tradeName: e.target.value }))}
                  placeholder="e.g. Apex Shoes"
                  className="w-full px-3 py-2 border rounded-md shadow-sm focus:ring-indigo-500 focus:border-indigo-500"
                />
              </div>
            </div>

            <div className="grid grid-cols-1 md:grid-cols-3 gap-5">
              <div>
                <label className="block text-sm font-medium text-slate-700 mb-1">State Code</label>
                <input
                  type="text"
                  value={form.stateCode || '27'}
                  readOnly
                  className="w-full px-3 py-2 border rounded-md bg-slate-50 text-slate-600 font-mono"
                />
              </div>

              <div>
                <label className="block text-sm font-medium text-slate-700 mb-1">State Name</label>
                <input
                  type="text"
                  value={form.stateName || 'Maharashtra'}
                  readOnly
                  className="w-full px-3 py-2 border rounded-md bg-slate-50 text-slate-600"
                />
              </div>

              <div>
                <label className="block text-sm font-medium text-slate-700 mb-1">Default Price Mode</label>
                <select
                  value={form.defaultCalculationMode || 'EXCLUSIVE'}
                  onChange={(e) => setForm((prev) => ({ ...prev, defaultCalculationMode: e.target.value as any }))}
                  className="w-full px-3 py-2 border rounded-md shadow-sm focus:ring-indigo-500 focus:border-indigo-500"
                >
                  <option value="EXCLUSIVE">Exclusive (Selling Price + Tax)</option>
                  <option value="INCLUSIVE">Inclusive (MRP includes Tax)</option>
                </select>
              </div>
            </div>

            <div>
              <label className="block text-sm font-medium text-slate-700 mb-1">Registered Business Address</label>
              <textarea
                rows={2}
                value={form.registeredAddress || ''}
                onChange={(e) => setForm((prev) => ({ ...prev, registeredAddress: e.target.value }))}
                placeholder="Full address printed on tax invoices..."
                className="w-full px-3 py-2 border rounded-md shadow-sm focus:ring-indigo-500 focus:border-indigo-500"
              />
            </div>

            <div className="pt-4 border-t flex justify-end">
              <Button type="submit" disabled={saving} className="bg-indigo-600 hover:bg-indigo-700 text-white font-medium px-6 py-2">
                {saving ? 'Saving Settings...' : 'Save GST Settings'}
              </Button>
            </div>
          </form>
        </>
      )}
    </CardContent>
  </Card>
</div>
);

  if (isOpen) {
    return (
      <div className="fixed inset-0 z-50 bg-black/50 backdrop-blur-sm flex items-center justify-center p-4">
        <div className="w-full max-w-2xl">{content}</div>
      </div>
    );
  }

  return content;
}
