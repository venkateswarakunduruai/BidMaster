import React, { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import axiosClient, { resolveImageUrl } from '../api/axiosClient';

function toLocalDateTimeInput(iso) {
  const d = iso ? new Date(iso) : new Date();
  const offset = d.getTimezoneOffset() * 60000;
  return new Date(d.getTime() - offset).toISOString().slice(0, 16);
}

export default function CreateAuctionPage() {
  const { id } = useParams();
  const isEdit = Boolean(id);
  const navigate = useNavigate();

  const [form, setForm] = useState({
    productName: '',
    description: '',
    category: 'Electronics',
    imageUrl: '',
    startingPrice: '',
    minimumIncrement: '100',
    startTime: toLocalDateTimeInput(),
    endTime: toLocalDateTimeInput(new Date(Date.now() + 2 * 3600 * 1000)),
    featured: false,
  });

  const [uploading, setUploading] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!isEdit) return;
    axiosClient.get(`/api/auctions/${id}`).then((res) => {
      const a = res.data;
      setForm({
        productName: a.productName,
        description: a.description,
        category: a.category,
        imageUrl: a.imageUrl || '',
        startingPrice: String(a.startingPrice),
        minimumIncrement: String(a.minimumIncrement),
        startTime: toLocalDateTimeInput(a.startTime),
        endTime: toLocalDateTimeInput(a.endTime),
        featured: Boolean(a.featured),
      });
    }).catch((err) => setError(err.message));
  }, [id, isEdit]);

  async function handleImageUpload(e) {
    const file = e.target.files?.[0];
    if (!file) return;
    setUploading(true);
    setError('');
    const formData = new FormData();
    formData.append('file', file);
    try {
      const res = await axiosClient.post('/api/auctions/upload-image', formData, {
        headers: { 'Content-Type': 'multipart/form-data' },
      });
      setForm((prev) => ({ ...prev, imageUrl: res.data.imageUrl }));
    } catch (err) {
      setError(err.message || 'Image upload failed.');
    } finally {
      setUploading(false);
    }
  }

  async function handleSubmit(e) {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      const payload = {
        productName: form.productName.trim(),
        description: form.description.trim(),
        category: form.category,
        imageUrl: form.imageUrl.trim() || null,
        startingPrice: Number(form.startingPrice),
        minimumIncrement: Number(form.minimumIncrement),
        startTime: new Date(form.startTime).toISOString(),
        endTime: new Date(form.endTime).toISOString(),
        featured: form.featured,
      };
      if (isEdit) {
        await axiosClient.put(`/api/auctions/${id}`, payload);
      } else {
        await axiosClient.post('/api/auctions', payload);
      }
      navigate('/seller/dashboard');
    } catch (err) {
      setError(err.message || 'Failed to save auction.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="container py-4" style={{ maxWidth: 820 }}>
      <div className="bl-card p-4 p-md-5">
        <h2 className="fw-bold mb-1">{isEdit ? 'Edit Auction Listing' : 'Create New Auction'}</h2>
        <p className="text-muted small mb-4">Configure pricing, schedule, and product photos.</p>

        {error && <div className="alert alert-danger py-2 small">{error}</div>}

        <form onSubmit={handleSubmit}>
          <div className="row g-3">
            <div className="col-md-8">
              <label className="form-label small fw-semibold">Product Name</label>
              <input
                type="text"
                className="form-control"
                value={form.productName}
                onChange={(e) => setForm({ ...form, productName: e.target.value })}
                required
              />
            </div>
            <div className="col-md-4">
              <label className="form-label small fw-semibold">Category</label>
              <select
                className="form-select"
                value={form.category}
                onChange={(e) => setForm({ ...form, category: e.target.value })}
              >
                <option value="Electronics">Electronics</option>
                <option value="Watches">Watches</option>
                <option value="Art">Art</option>
                <option value="Vehicles">Vehicles</option>
                <option value="Collectibles">Collectibles</option>
                <option value="Fashion">Fashion</option>
                <option value="Other">Other</option>
              </select>
            </div>

            <div className="col-12">
              <label className="form-label small fw-semibold">Product Description</label>
              <textarea
                className="form-control"
                rows="3"
                value={form.description}
                onChange={(e) => setForm({ ...form, description: e.target.value })}
                required
              />
            </div>

            <div className="col-md-6">
              <label className="form-label small fw-semibold">Upload Product Image (JPG/PNG/WebP, max 5MB)</label>
              <input
                type="file"
                accept=".jpg,.jpeg,.png,.webp"
                className="form-control"
                onChange={handleImageUpload}
                disabled={uploading}
              />
            </div>
            <div className="col-md-6">
              <label className="form-label small fw-semibold">Or Image URL</label>
              <input
                type="text"
                className="form-control"
                placeholder="https://..."
                value={form.imageUrl}
                onChange={(e) => setForm({ ...form, imageUrl: e.target.value })}
              />
            </div>

            {form.imageUrl && (
              <div className="col-12">
                <img
                  src={resolveImageUrl(form.imageUrl)}
                  alt="Preview"
                  className="rounded-3 border"
                  style={{ maxHeight: 180, objectFit: 'cover' }}
                />
              </div>
            )}

            <div className="col-md-6">
              <label className="form-label small fw-semibold">Starting Price (₹)</label>
              <input
                type="number"
                min="1"
                step="1"
                className="form-control"
                value={form.startingPrice}
                onChange={(e) => setForm({ ...form, startingPrice: e.target.value })}
                required
              />
            </div>
            <div className="col-md-6">
              <label className="form-label small fw-semibold">Minimum Bid Increment (₹)</label>
              <input
                type="number"
                min="1"
                step="1"
                className="form-control"
                value={form.minimumIncrement}
                onChange={(e) => setForm({ ...form, minimumIncrement: e.target.value })}
                required
              />
            </div>

            <div className="col-md-6">
              <label className="form-label small fw-semibold">Auction Start Time</label>
              <input
                type="datetime-local"
                className="form-control"
                value={form.startTime}
                onChange={(e) => setForm({ ...form, startTime: e.target.value })}
                required
              />
            </div>
            <div className="col-md-6">
              <label className="form-label small fw-semibold">Auction End Time</label>
              <input
                type="datetime-local"
                className="form-control"
                value={form.endTime}
                onChange={(e) => setForm({ ...form, endTime: e.target.value })}
                required
              />
            </div>

            <div className="col-12">
              <div className="form-check">
                <input
                  id="featuredChk"
                  type="checkbox"
                  className="form-check-input"
                  checked={form.featured}
                  onChange={(e) => setForm({ ...form, featured: e.target.checked })}
                />
                <label className="form-check-label small" htmlFor="featuredChk">
                  Highlight as Featured Auction
                </label>
              </div>
            </div>
          </div>

          <div className="d-flex gap-2 mt-4">
            <button type="submit" className="btn btn-primary fw-semibold px-4" disabled={submitting || uploading}>
              {submitting ? 'Saving...' : isEdit ? 'Update Auction' : 'Publish Auction'}
            </button>
            <button type="button" className="btn btn-outline-secondary" onClick={() => navigate('/seller/dashboard')}>
              Cancel
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
