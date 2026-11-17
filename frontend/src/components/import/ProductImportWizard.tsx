import { useState, useEffect } from 'react'
import { 
  FileSpreadsheet, 
  Upload, 
  Download, 
  CheckCircle2, 
  AlertCircle, 
  Lock, 
  Unlock, 
  Trash2, 
  Image as ImageIcon
} from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { 
  downloadExcelTemplate, 
  uploadImportDraft, 
  getImportDrafts, 
  deleteImportDraft, 
  commitImportDraft, 
  getImportHistories 
} from '@/api/import'
import type { 
  ImportDraftDto, 
  ImportSummaryDto 
} from '@/types/enterprise'

export function ProductImportWizard() {
  const [drafts, setDrafts] = useState<ImportDraftDto[]>([])
  const [selectedDraft, setSelectedDraft] = useState<ImportDraftDto | null>(null)
  const [histories, setHistories] = useState<ImportSummaryDto[]>([])
  const [loading, setLoading] = useState(false)
  const [msg, setMsg] = useState<{ text: string; type: 'success' | 'error' } | null>(null)

  // Upload Form State
  const [excelFile, setExcelFile] = useState<File | null>(null)
  const [imagesZip, setImagesZip] = useState<File | null>(null)
  const [draftName, setDraftName] = useState('')

  // Duplicate Resolution State
  const [duplicateDecision, setDuplicateDecision] = useState<'SKIP' | 'UPDATE' | 'NEW_SKU'>('SKIP')
  const [committing, setCommitting] = useState(false)

  const [activeTab, setActiveTab] = useState<'upload' | 'drafts' | 'history'>('upload')

  useEffect(() => {
    loadDrafts()
    loadHistories()
  }, [])

  const loadDrafts = async () => {
    try {
      const data = await getImportDrafts()
      setDrafts(data)
    } catch {}
  }

  const loadHistories = async () => {
    try {
      const data = await getImportHistories()
      setHistories(data)
    } catch {}
  }

  const handleDownloadTemplate = async () => {
    try {
      const blob = await downloadExcelTemplate()
      const url = window.URL.createObjectURL(blob)
      const a = document.createElement('a')
      a.href = url
      a.download = 'product_import_template.xlsx'
      a.click()
    } catch {
      setMsg({ text: 'Failed to download Excel template', type: 'error' })
    }
  }

  const handleUploadDraft = async (e: React.FormEvent) => {
    e.preventDefault()
    if (!excelFile) {
      setMsg({ text: 'Please select an Excel file (.xlsx)', type: 'error' })
      return
    }
    setLoading(true)
    setMsg(null)
    try {
      const draft = await uploadImportDraft(excelFile, imagesZip || undefined, draftName || undefined)
      setMsg({ text: `Draft '${draft.draftName}' created with ${draft.totalProducts} products and ${draft.totalVariants} variants!`, type: 'success' })
      setExcelFile(null)
      setImagesZip(null)
      setDraftName('')
      loadDrafts()
      setSelectedDraft(draft)
      setActiveTab('drafts')
    } catch (err: any) {
      setMsg({ text: err.response?.data?.message || err.message || 'Import upload failed', type: 'error' })
    } finally {
      setLoading(false)
    }
  }

  const handleCommit = async () => {
    if (!selectedDraft) return
    setCommitting(true)
    setMsg(null)
    try {
      const summary = await commitImportDraft({
        draftId: selectedDraft.id,
        duplicateDecision: duplicateDecision
      })
      setMsg({ 
        text: `Import completed! Created: ${summary.newProducts} products, ${summary.newVariants} variants. Updated: ${summary.updatedProducts}. Skipped: ${summary.skippedRecords}. Failed: ${summary.failedRecords}`, 
        type: 'success' 
      })
      loadDrafts()
      loadHistories()
      setSelectedDraft(null)
      setActiveTab('history')
    } catch (err: any) {
      setMsg({ text: err.response?.data?.message || err.message || 'Commit failed', type: 'error' })
    } finally {
      setCommitting(false)
    }
  }

  const handleDeleteDraft = async (id: number) => {
    if (!confirm('Are you sure you want to delete this draft?')) return
    try {
      await deleteImportDraft(id)
      loadDrafts()
      if (selectedDraft?.id === id) setSelectedDraft(null)
    } catch (e: any) {
      alert(e.response?.data?.message || 'Failed to delete draft')
    }
  }

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex flex-col md:flex-row justify-between items-start md:items-center gap-4 bg-white p-5 rounded-xl border shadow-sm">
        <div>
          <div className="flex items-center gap-2">
            <h2 className="text-2xl font-bold flex items-center gap-2 text-slate-900">
              <FileSpreadsheet className="w-6 h-6 text-emerald-600" />
              Excel Product & Inventory Import
            </h2>
            <Badge className="bg-emerald-600">FREE FEATURE</Badge>
          </div>
          <p className="text-sm text-slate-500 mt-1">
            Bulk catalog onboarding via 2-sheet Excel template with image ZIP processing, draft lifecycle, and opening stock control.
          </p>
        </div>
        <div className="flex gap-2">
          <Button variant="outline" onClick={handleDownloadTemplate} className="flex items-center gap-2">
            <Download className="w-4 h-4 text-emerald-700" />
            Download Excel Template (.xlsx)
          </Button>
        </div>
      </div>

      {msg && (
        <div className={`p-4 rounded-lg flex items-center gap-3 text-sm font-medium ${
          msg.type === 'success' ? 'bg-emerald-50 text-emerald-800 border border-emerald-200' : 'bg-red-50 text-red-800 border border-red-200'
        }`}>
          {msg.type === 'success' ? <CheckCircle2 className="w-5 h-5 text-emerald-600" /> : <AlertCircle className="w-5 h-5 text-red-600" />}
          <span>{msg.text}</span>
        </div>
      )}

      {/* Tabs */}
      <div className="flex bg-slate-100 p-1 rounded-lg w-fit">
        <button
          onClick={() => setActiveTab('upload')}
          className={`px-4 py-2 text-xs font-semibold rounded-md transition-all ${
            activeTab === 'upload' ? 'bg-white shadow-sm text-emerald-700' : 'text-slate-600'
          }`}
        >
          1. Upload & Validation
        </button>
        <button
          onClick={() => setActiveTab('drafts')}
          className={`px-4 py-2 text-xs font-semibold rounded-md transition-all ${
            activeTab === 'drafts' ? 'bg-white shadow-sm text-emerald-700' : 'text-slate-600'
          }`}
        >
          2. Active Drafts ({drafts.length}/5)
        </button>
        <button
          onClick={() => setActiveTab('history')}
          className={`px-4 py-2 text-xs font-semibold rounded-md transition-all ${
            activeTab === 'history' ? 'bg-white shadow-sm text-emerald-700' : 'text-slate-600'
          }`}
        >
          3. Import History ({histories.length})
        </button>
      </div>

      {/* Tab 1: Upload */}
      {activeTab === 'upload' && (
        <Card>
          <CardHeader>
            <CardTitle className="text-lg">Upload Product Catalog & Variants</CardTitle>
            <CardDescription>
              Select your filled 2-sheet template (`Products` and `Product Variants`). Optionally include an image ZIP file containing article images named `ART-SP-001.jpg`.
            </CardDescription>
          </CardHeader>
          <CardContent>
            <form onSubmit={handleUploadDraft} className="space-y-4 max-w-xl">
              <div>
                <label className="text-xs font-bold text-slate-700 uppercase">Draft Name (Optional)</label>
                <input 
                  type="text" 
                  placeholder="e.g. Summer Collection 2026 Import"
                  value={draftName}
                  onChange={e => setDraftName(e.target.value)}
                  className="w-full mt-1 p-2 border rounded-md text-sm"
                />
              </div>

              <div className="border-2 border-dashed border-slate-200 rounded-xl p-6 text-center hover:border-emerald-400 transition-colors">
                <FileSpreadsheet className="w-10 h-10 text-emerald-600 mx-auto mb-2" />
                <span className="text-sm font-semibold text-slate-800 block">Select Excel Workbook (*.xlsx)</span>
                <span className="text-xs text-slate-500 block mb-3">Sheet 1: Products, Sheet 2: Product Variants</span>
                <input 
                  type="file" 
                  accept=".xlsx"
                  onChange={e => setExcelFile(e.target.files?.[0] || null)}
                  className="text-xs text-slate-600 file:mr-4 file:py-1.5 file:px-3 file:rounded-md file:border-0 file:text-xs file:font-semibold file:bg-emerald-50 file:text-emerald-700 hover:file:bg-emerald-100"
                />
                {excelFile && <div className="text-xs text-emerald-700 font-semibold mt-2">Selected: {excelFile.name} ({(excelFile.size / 1024).toFixed(1)} KB)</div>}
              </div>

              <div className="border-2 border-dashed border-slate-200 rounded-xl p-6 text-center hover:border-blue-400 transition-colors">
                <ImageIcon className="w-10 h-10 text-blue-600 mx-auto mb-2" />
                <span className="text-sm font-semibold text-slate-800 block">Optional: Product Images Archive (*.zip)</span>
                <span className="text-xs text-slate-500 block mb-3">Max 50MB. File name `ART-001.jpg` automatically matches Article Number `ART-001`.</span>
                <input 
                  type="file" 
                  accept=".zip"
                  onChange={e => setImagesZip(e.target.files?.[0] || null)}
                  className="text-xs text-slate-600 file:mr-4 file:py-1.5 file:px-3 file:rounded-md file:border-0 file:text-xs file:font-semibold file:bg-blue-50 file:text-blue-700 hover:file:bg-blue-100"
                />
                {imagesZip && <div className="text-xs text-blue-700 font-semibold mt-2">Selected: {imagesZip.name} ({(imagesZip.size / (1024 * 1024)).toFixed(2)} MB)</div>}
              </div>

              <div className="pt-2">
                <Button type="submit" disabled={loading} className="w-full bg-emerald-600 hover:bg-emerald-700 text-white flex items-center justify-center gap-2">
                  <Upload className="w-4 h-4" />
                  {loading ? 'Validating & Parsing Excel...' : 'Upload & Create Draft'}
                </Button>
              </div>
            </form>
          </CardContent>
        </Card>
      )}

      {/* Tab 2: Drafts & Review */}
      {activeTab === 'drafts' && (
        <div className="space-y-6">
          <Card>
            <CardHeader>
              <CardTitle className="text-lg">Active Import Drafts (Max 5 per tenant)</CardTitle>
              <CardDescription>
                Drafts retain validation state for 30 days with a 7-day recovery grace period. Single user edit lock prevents concurrent overwrites.
              </CardDescription>
            </CardHeader>
            <CardContent>
              {drafts.length === 0 ? (
                <div className="text-center py-8 text-slate-400">
                  No active drafts found. Upload an Excel workbook in step 1.
                </div>
              ) : (
                <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                  {drafts.map(d => (
                    <div 
                      key={d.id} 
                      onClick={() => setSelectedDraft(d)}
                      className={`p-4 rounded-xl border cursor-pointer transition-all ${
                        selectedDraft?.id === d.id ? 'border-emerald-500 bg-emerald-50/30 ring-2 ring-emerald-500/20' : 'hover:border-slate-300 bg-white'
                      }`}
                    >
                      <div className="flex justify-between items-start">
                        <div>
                          <h4 className="font-bold text-slate-900">{d.draftName}</h4>
                          <span className="text-xs text-slate-500 font-mono">{d.fileName}</span>
                        </div>
                        <Badge className={d.status === 'VALIDATED' ? 'bg-emerald-600' : 'bg-slate-500'}>
                          {d.status}
                        </Badge>
                      </div>

                      <div className="grid grid-cols-2 gap-2 mt-3 pt-3 border-t text-xs text-slate-600">
                        <div>Products: <b>{d.totalProducts}</b></div>
                        <div>Variants: <b>{d.totalVariants}</b></div>
                        <div>Expires: {d.expiresAt.substring(0, 10)}</div>
                        <div className="flex items-center gap-1">
                          {d.locked ? <Lock className="w-3.5 h-3.5 text-amber-600" /> : <Unlock className="w-3.5 h-3.5 text-emerald-600" />}
                          <span>{d.locked ? `Locked by ${d.currentEditorUsername}` : 'Unlocked'}</span>
                        </div>
                      </div>

                      <div className="flex justify-end gap-2 mt-3 pt-2">
                        <Button 
                          size="sm" 
                          variant="ghost" 
                          onClick={(e) => { e.stopPropagation(); handleDeleteDraft(d.id); }}
                          className="text-red-600 hover:bg-red-50"
                        >
                          <Trash2 className="w-4 h-4" />
                        </Button>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </CardContent>
          </Card>

          {/* Selected Draft Commit & Duplicate Handling Box */}
          {selectedDraft && (
            <Card className="border-emerald-300 bg-emerald-50/20">
              <CardHeader>
                <CardTitle className="text-lg text-emerald-950">
                  Commit Draft: {selectedDraft.draftName}
                </CardTitle>
                <CardDescription>
                  Configure duplicate record handling before committing catalog and variants to database.
                </CardDescription>
              </CardHeader>
              <CardContent className="space-y-4">
                <div className="bg-white p-4 rounded-xl border">
                  <label className="text-xs font-bold text-slate-700 uppercase block mb-2">
                    Duplicate Item Resolution Policy
                  </label>
                  <div className="grid grid-cols-1 md:grid-cols-3 gap-3">
                    <label className={`p-3 rounded-lg border cursor-pointer flex flex-col gap-1 ${
                      duplicateDecision === 'SKIP' ? 'border-emerald-500 bg-emerald-50' : 'hover:bg-slate-50'
                    }`}>
                      <div className="flex items-center gap-2">
                        <input 
                          type="radio" 
                          name="dup" 
                          value="SKIP" 
                          checked={duplicateDecision === 'SKIP'} 
                          onChange={() => setDuplicateDecision('SKIP')}
                        />
                        <span className="font-bold text-sm text-slate-900">SKIP Existing</span>
                      </div>
                      <span className="text-xs text-slate-500">Keep existing product/variant without modifying them.</span>
                    </label>

                    <label className={`p-3 rounded-lg border cursor-pointer flex flex-col gap-1 ${
                      duplicateDecision === 'UPDATE' ? 'border-emerald-500 bg-emerald-50' : 'hover:bg-slate-50'
                    }`}>
                      <div className="flex items-center gap-2">
                        <input 
                          type="radio" 
                          name="dup" 
                          value="UPDATE" 
                          checked={duplicateDecision === 'UPDATE'} 
                          onChange={() => setDuplicateDecision('UPDATE')}
                        />
                        <span className="font-bold text-sm text-slate-900">UPDATE Metadata</span>
                      </div>
                      <span className="text-xs text-slate-500">Updates selling price, MRP, description. Strictly never updates inventory quantity!</span>
                    </label>

                    <label className={`p-3 rounded-lg border cursor-pointer flex flex-col gap-1 ${
                      duplicateDecision === 'NEW_SKU' ? 'border-emerald-500 bg-emerald-50' : 'hover:bg-slate-50'
                    }`}>
                      <div className="flex items-center gap-2">
                        <input 
                          type="radio" 
                          name="dup" 
                          value="NEW_SKU" 
                          checked={duplicateDecision === 'NEW_SKU'} 
                          onChange={() => setDuplicateDecision('NEW_SKU')}
                        />
                        <span className="font-bold text-sm text-slate-900">CREATE New SKU</span>
                      </div>
                      <span className="text-xs text-slate-500">Appends suffix to avoid collisions and creates separate stock.</span>
                    </label>
                  </div>
                </div>

                <div className="p-3 bg-amber-50 border border-amber-200 rounded-lg text-xs text-amber-800">
                  <b>Strict Business Rule:</b> Initial opening stock is recorded ONLY for newly created items. Existing inventory quantity is NEVER modified via Excel import.
                </div>

                <Button 
                  onClick={handleCommit} 
                  disabled={committing} 
                  className="bg-emerald-600 hover:bg-emerald-700 text-white font-bold flex items-center gap-2"
                >
                  <CheckCircle2 className="w-4 h-4" />
                  {committing ? 'Committing Import to Database...' : 'Commit & Import Products'}
                </Button>
              </CardContent>
            </Card>
          )}
        </div>
      )}

      {/* Tab 3: Non-Deletable History */}
      {activeTab === 'history' && (
        <Card>
          <CardHeader>
            <CardTitle className="text-lg">Product Import Audit History (Non-Deletable)</CardTitle>
            <CardDescription>
              Complete immutable ledger of all product import operations with counts and error breakdown.
            </CardDescription>
          </CardHeader>
          <CardContent>
            {histories.length === 0 ? (
              <div className="text-center py-8 text-slate-400">
                No past imports recorded yet.
              </div>
            ) : (
              <div className="border rounded-lg overflow-x-auto">
                <table className="w-full text-sm text-left">
                  <thead className="bg-slate-100 text-slate-700 text-xs uppercase font-semibold">
                    <tr>
                      <th className="px-4 py-3">Import #</th>
                      <th className="px-4 py-3">Date</th>
                      <th className="px-4 py-3">File</th>
                      <th className="px-4 py-3">Imported By</th>
                      <th className="px-4 py-3 text-center">New Products</th>
                      <th className="px-4 py-3 text-center">New Variants</th>
                      <th className="px-4 py-3 text-center">Updated</th>
                      <th className="px-4 py-3 text-center">Skipped</th>
                      <th className="px-4 py-3 text-center">Status</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {histories.map(h => (
                      <tr key={h.id} className="hover:bg-slate-50">
                        <td className="px-4 py-2.5 font-mono font-bold text-slate-900">{h.importNumber}</td>
                        <td className="px-4 py-2.5 text-xs text-slate-500">{h.createdAt ? h.createdAt.substring(0, 10) : '-'}</td>
                        <td className="px-4 py-2.5 text-slate-700 text-xs font-mono">{h.fileName}</td>
                        <td className="px-4 py-2.5 text-slate-700">{h.importedBy}</td>
                        <td className="px-4 py-2.5 text-center font-bold text-emerald-700">{h.newProducts}</td>
                        <td className="px-4 py-2.5 text-center font-bold text-emerald-700">{h.newVariants}</td>
                        <td className="px-4 py-2.5 text-center font-bold text-blue-700">{h.updatedProducts}</td>
                        <td className="px-4 py-2.5 text-center font-bold text-slate-500">{h.skippedRecords}</td>
                        <td className="px-4 py-2.5 text-center">
                          <Badge className={h.status === 'SUCCESS' ? 'bg-emerald-600' : (h.status === 'PARTIAL_SUCCESS' ? 'bg-amber-600' : 'bg-red-600')}>
                            {h.status}
                          </Badge>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </CardContent>
        </Card>
      )}
    </div>
  )
}
