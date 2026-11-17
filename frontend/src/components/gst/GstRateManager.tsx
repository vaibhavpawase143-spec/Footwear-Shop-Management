import { useState, useEffect } from 'react';
import { Button } from '@/components/ui/button';
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card';
import { Badge } from '@/components/ui/badge';
import { gstApi } from '@/api/gst';
import type { GstRate, GstCategorySetting } from '@/types/gst';
import { Percent, Plus, Tag, CheckCircle2, AlertCircle } from 'lucide-react';

export function GstRateManager() {
  const [rates, setRates] = useState<GstRate[]>([]);
  const [categories, setCategories] = useState<GstCategorySetting[]>([]);
  const [loading, setLoading] = useState(false);
  const [newRatePercent, setNewRatePercent] = useState('');
  const [newRateName, setNewRateName] = useState('');
  const [showAddRate, setShowAddRate] = useState(false);
  const [msg, setMsg] = useState<{ text: string; type: 'success' | 'error' } | null>(null);

  useEffect(() => {
    loadData();
  }, []);

  const loadData = async () => {
    setLoading(true);
    try {
      const [r, c] = await Promise.all([gstApi.getRates(), gstApi.getCategorySettings()]);
      setRates(r);
      setCategories(c);
    } catch (e: any) {
      setMsg({ text: 'Failed to load rates: ' + (e.response?.data?.message || e.message), type: 'error' });
    } finally {
      setLoading(false);
    }
  };

  const handleCreateCustomRate = async (e: React.FormEvent) => {
    e.preventDefault();
    const val = parseFloat(newRatePercent);
    if (isNaN(val) || val < 0 || val > 100) {
      setMsg({ text: 'Please enter a valid rate percentage between 0 and 100', type: 'error' });
      return;
    }

    try {
      await gstApi.createCustomRate({
        ratePercentage: val,
        displayName: newRateName || `${val}% GST`,
      });
      setMsg({ text: `Custom rate ${val}% created successfully!`, type: 'success' });
      setNewRatePercent('');
      setNewRateName('');
      setShowAddRate(false);
      loadData();
    } catch (e: any) {
      setMsg({ text: 'Failed to create rate: ' + (e.response?.data?.message || e.message), type: 'error' });
    }
  };

  return (
    <div className="space-y-6">
      {msg && (
        <div
          className={`p-4 rounded-lg text-sm flex items-center gap-2 ${
            msg.type === 'success' ? 'bg-emerald-50 text-emerald-800 border border-emerald-200' : 'bg-rose-50 text-rose-800 border border-rose-200'
          }`}
        >
          {msg.type === 'success' ? <CheckCircle2 className="w-5 h-5 text-emerald-600" /> : <AlertCircle className="w-5 h-5 text-rose-600" />}
          {msg.text}
        </div>
      )}

      {/* Available Rates */}
      <Card>
        <CardHeader className="flex flex-row items-center justify-between pb-3">
          <div>
            <CardTitle className="text-lg flex items-center gap-2">
              <Percent className="w-5 h-5 text-indigo-600" />
              GST Tax Rates
            </CardTitle>
            <CardDescription>Standard statutory rates and custom rate slabs</CardDescription>
          </div>
          <Button
            size="sm"
            onClick={() => setShowAddRate(!showAddRate)}
            className="bg-indigo-600 hover:bg-indigo-700 text-white gap-1"
          >
            <Plus className="w-4 h-4" />
            Add Custom Rate
          </Button>
        </CardHeader>
        <CardContent>
          {showAddRate && (
            <form onSubmit={handleCreateCustomRate} className="mb-6 p-4 bg-slate-50 border rounded-lg space-y-4">
              <h4 className="text-sm font-semibold text-slate-800">Add New Custom GST Slab</h4>
              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                <div>
                  <label className="block text-xs font-medium text-slate-600 mb-1">Percentage (%) *</label>
                  <input
                    type="number"
                    step="0.01"
                    min="0"
                    max="100"
                    placeholder="e.g. 6.50"
                    value={newRatePercent}
                    onChange={(e) => setNewRatePercent(e.target.value)}
                    className="w-full px-3 py-2 border rounded-md text-sm"
                    required
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-600 mb-1">Display Label *</label>
                  <input
                    type="text"
                    placeholder="e.g. Footwear Concessional 6.5%"
                    value={newRateName}
                    onChange={(e) => setNewRateName(e.target.value)}
                    className="w-full px-3 py-2 border rounded-md text-sm"
                    required
                  />
                </div>
              </div>
              <div className="flex justify-end gap-2">
                <Button size="sm" variant="outline" type="button" onClick={() => setShowAddRate(false)}>
                  Cancel
                </Button>
                <Button size="sm" type="submit" className="bg-indigo-600 text-white">
                  Save Custom Rate
                </Button>
              </div>
            </form>
          )}

          {loading && rates.length === 0 ? (
            <div className="py-8 text-center text-slate-400">Loading rates and categories...</div>
          ) : (
            <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-6 gap-3">
              {rates.map((rate) => (
                <div
                  key={rate.rateId}
                  className="p-4 rounded-xl border bg-white shadow-sm hover:shadow-md transition text-center flex flex-col justify-between"
                >
                  <div>
                    <div className="text-2xl font-bold text-slate-900">{rate.ratePercentage}%</div>
                    <div className="text-xs text-slate-500 font-medium truncate mt-1">{rate.displayName}</div>
                  </div>
                  <div className="mt-3">
                    <Badge variant={rate.isStandard ? 'outline' : 'secondary'} className="text-[10px]">
                      {rate.isStandard ? 'Standard' : 'Custom'}
                    </Badge>
                  </div>
                </div>
              ))}
            </div>
          )}
        </CardContent>
      </Card>

      {/* Category HSN & GST Mapping */}
      <Card>
        <CardHeader>
          <CardTitle className="text-lg flex items-center gap-2">
            <Tag className="w-5 h-5 text-indigo-600" />
            Category HSN & Default GST Mapping
          </CardTitle>
          <CardDescription>
            Footwear chapter 64: HSN 6401–6405 (Default 12% standard, or 5% under threshold, 18% leather goods).
          </CardDescription>
        </CardHeader>
        <CardContent>
          <div className="overflow-x-auto">
            <table className="w-full text-sm text-left border-collapse">
              <thead>
                <tr className="border-b bg-slate-50 text-slate-600">
                  <th className="py-3 px-4 font-semibold">Category Name</th>
                  <th className="py-3 px-4 font-semibold">HSN Code</th>
                  <th className="py-3 px-4 font-semibold">Default GST Rate</th>
                  <th className="py-3 px-4 font-semibold">Status</th>
                </tr>
              </thead>
              <tbody className="divide-y text-slate-700">
                {categories.length === 0 ? (
                  <tr>
                    <td colSpan={4} className="py-6 text-center text-slate-400">
                      Standard footwear categories inherit Chapter 64 HSN 6403 @ 12% GST
                    </td>
                  </tr>
                ) : (
                  categories.map((cat) => (
                    <tr key={cat.categorySettingId} className="hover:bg-slate-50">
                      <td className="py-3 px-4 font-medium">{cat.categoryName || `Category #${cat.categoryId}`}</td>
                      <td className="py-3 px-4 font-mono font-medium">{cat.hsnCode}</td>
                      <td className="py-3 px-4 font-semibold text-indigo-600">{cat.ratePercentage}%</td>
                      <td className="py-3 px-4">
                        <Badge variant="default" className="text-xs">Active</Badge>
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </CardContent>
      </Card>
    </div>
  );
}
