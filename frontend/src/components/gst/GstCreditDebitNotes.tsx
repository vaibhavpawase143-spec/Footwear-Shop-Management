import { useState, useEffect } from 'react';
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card';
import { Badge } from '@/components/ui/badge';
import { gstApi } from '@/api/gst';
import type { GstCreditDebitNote } from '@/types/gst';
import { CheckCircle2, AlertCircle, FileMinus } from 'lucide-react';

export function GstCreditDebitNotes() {
  const [notes, setNotes] = useState<GstCreditDebitNote[]>([]);
  const [loading, setLoading] = useState(false);
  const [msg, setMsg] = useState<{ text: string; type: 'success' | 'error' } | null>(null);

  useEffect(() => {
    loadNotes();
  }, []);

  const loadNotes = async () => {
    setLoading(true);
    try {
      const data = await gstApi.getCreditDebitNotes();
      setNotes(data);
    } catch (e: any) {
      setMsg({ text: 'Failed to load Credit/Debit notes: ' + (e.response?.data?.message || e.message), type: 'error' });
    } finally {
      setLoading(false);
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

      <Card>
        <CardHeader className="flex flex-row items-center justify-between">
          <div>
            <CardTitle className="text-lg flex items-center gap-2">
              <FileMinus className="w-5 h-5 text-indigo-600" />
              GST Credit Notes & Debit Notes
            </CardTitle>
            <CardDescription>
              Output tax adjustments for returns, discounts, and value corrections linked to original tax invoices.
            </CardDescription>
          </div>
        </CardHeader>
        <CardContent>
          <div className="overflow-x-auto">
            <table className="w-full text-sm text-left border-collapse">
              <thead>
                <tr className="border-b bg-slate-50 text-slate-600">
                  <th className="py-3 px-4 font-semibold">Note Number</th>
                  <th className="py-3 px-4 font-semibold">Type</th>
                  <th className="py-3 px-4 font-semibold">Original Invoice</th>
                  <th className="py-3 px-4 font-semibold">Reason</th>
                  <th className="py-3 px-4 font-semibold text-right">Taxable Adjustment</th>
                  <th className="py-3 px-4 font-semibold text-right">Tax Adjustment</th>
                  <th className="py-3 px-4 font-semibold text-right">Total Adjustment</th>
                  <th className="py-3 px-4 font-semibold text-center">Status</th>
                </tr>
              </thead>
              <tbody className="divide-y text-slate-700">
                {loading ? (
                  <tr>
                    <td colSpan={8} className="py-8 text-center text-slate-400">Loading Credit/Debit notes...</td>
                  </tr>
                ) : notes.length === 0 ? (
                  <tr>
                    <td colSpan={8} className="py-8 text-center text-slate-400">
                      No Credit or Debit notes issued yet. Credit notes are generated upon footwear sales returns.
                    </td>
                  </tr>
                ) : (
                  notes.map((note) => (
                    <tr key={note.noteId} className="hover:bg-slate-50">
                      <td className="py-3 px-4 font-mono font-medium text-slate-900">{note.noteNumber}</td>
                      <td className="py-3 px-4">
                        <Badge
                          variant={note.noteType.includes('CREDIT') ? 'default' : 'secondary'}
                          className="text-xs"
                        >
                          {note.noteType.replace('_', ' ')}
                        </Badge>
                      </td>
                      <td className="py-3 px-4 font-mono text-xs text-indigo-600 font-medium">
                        {note.originalInvoiceNumber}
                      </td>
                      <td className="py-3 px-4 text-slate-600">{note.reason}</td>
                      <td className="py-3 px-4 text-right font-mono">₹{note.totalTaxableAmount?.toFixed(2)}</td>
                      <td className="py-3 px-4 text-right font-mono text-emerald-600 font-medium">
                        -₹{note.totalTaxAmount?.toFixed(2)}
                      </td>
                      <td className="py-3 px-4 text-right font-mono font-bold text-slate-900">
                        ₹{note.grandTotal?.toFixed(2)}
                      </td>
                      <td className="py-3 px-4 text-center">
                        <Badge variant="outline" className="text-xs">
                          {note.noteStatus}
                        </Badge>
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
