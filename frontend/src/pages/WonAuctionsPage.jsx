import React, { useEffect, useState, useCallback } from 'react';
import axiosClient, { formatCurrency } from '../api/axiosClient';
import { useAuth } from '../context/AuthContext';

export default function WonAuctionsPage() {
  const { user } = useAuth();
  const [wonAuctions, setWonAuctions] = useState([]);
  const [payments, setPayments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [payingId, setPayingId] = useState(null);
  const [feedback, setFeedback] = useState({ type: '', text: '' });

  const loadData = useCallback(async () => {
    setLoading(true);
    try {
      const [wonRes, payRes] = await Promise.all([
        axiosClient.get('/api/users/me/won-auctions'),
        axiosClient.get('/api/payments/my'),
      ]);
      setWonAuctions(wonRes.data || []);
      setPayments(payRes.data || []);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  async function handlePayNow(auction) {
    setFeedback({ type: '', text: '' });
    setPayingId(auction.id);

    try {
      const orderRes = await axiosClient.post('/api/payments/orders', { auctionId: auction.id });
      const order = orderRes.data;

      if (!window.Razorpay) {
        throw new Error('Razorpay Checkout SDK failed to load. Please refresh and try again.');
      }

      const options = {
        key: order.razorpayKeyId,
        amount: order.amountInPaise,
        currency: order.currency,
        name: 'BidLive Auctions',
        description: `Settlement for ${order.productName}`,
        order_id: order.razorpayOrderId,
        prefill: {
          name: user?.name || '',
          email: user?.email || '',
        },
        handler: async (rzpResponse) => {
          try {
            await axiosClient.post('/api/payments/verify', {
              razorpayOrderId: rzpResponse.razorpay_order_id,
              razorpayPaymentId: rzpResponse.razorpay_payment_id,
              razorpaySignature: rzpResponse.razorpay_signature,
            });
            setFeedback({
              type: 'success',
              text: `Payment verified and completed for "${auction.productName}"!`,
            });
            await loadData();
          } catch (verifyErr) {
            setFeedback({ type: 'danger', text: verifyErr.message || 'Payment signature verification failed.' });
          } finally {
            setPayingId(null);
          }
        },
        modal: {
          ondismiss: () => setPayingId(null),
        },
      };

      const rzp = new window.Razorpay(options);
      rzp.on('payment.failed', (resp) => {
        setFeedback({ type: 'danger', text: resp?.error?.description || 'Razorpay payment failed.' });
        setPayingId(null);
      });
      rzp.open();
    } catch (err) {
      setFeedback({ type: 'danger', text: err.message || 'Unable to initiate payment.' });
      setPayingId(null);
    }
  }

  if (loading) return <div className="container py-5 text-center"><div className="spinner-border text-primary"></div></div>;

  return (
    <div className="container py-4">
      <h2 className="fw-bold mb-1">Won Auctions &amp; Payments</h2>
      <p className="text-muted small mb-4">Complete verified Razorpay settlements for auctions you have won.</p>

      {feedback.text && <div className={`alert alert-${feedback.type}`}>{feedback.text}</div>}

      <div className="bl-card p-4 mb-4">
        <h5 className="fw-bold mb-3">Auctions Won</h5>
        {wonAuctions.length === 0 ? (
          <p className="text-muted mb-0">You have not won any completed auctions yet.</p>
        ) : (
          <div className="table-responsive">
            <table className="table align-middle mb-0">
              <thead>
                <tr>
                  <th>Product</th>
                  <th>Winning Amount</th>
                  <th>Ended</th>
                  <th>Status</th>
                  <th>Action</th>
                </tr>
              </thead>
              <tbody>
                {wonAuctions.map((a) => (
                  <tr key={a.id}>
                    <td className="fw-semibold">{a.productName}</td>
                    <td className="fw-bold text-success num">{formatCurrency(a.currentHighestBid)}</td>
                    <td className="small text-muted">{new Date(a.endTime).toLocaleString()}</td>
                    <td>
                      {a.paid ? (
                        <span className="badge bg-success">PAID</span>
                      ) : (
                        <span className="badge bg-warning text-dark">PAYMENT PENDING</span>
                      )}
                    </td>
                    <td>
                      {!a.paid && (
                        <button
                          type="button"
                          className="btn btn-success btn-sm fw-semibold"
                          disabled={payingId === a.id}
                          onClick={() => handlePayNow(a)}
                        >
                          {payingId === a.id ? 'Processing...' : 'Pay with Razorpay'}
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      <div className="bl-card p-4">
        <h5 className="fw-bold mb-3">Payment History</h5>
        {payments.length === 0 ? (
          <p className="text-muted mb-0">No payment orders recorded yet.</p>
        ) : (
          <div className="table-responsive">
            <table className="table table-sm align-middle mb-0">
              <thead>
                <tr>
                  <th>Order ID</th>
                  <th>Payment ID</th>
                  <th>Product</th>
                  <th>Amount</th>
                  <th>Status</th>
                  <th>Updated</th>
                </tr>
              </thead>
              <tbody>
                {payments.map((p) => (
                  <tr key={p.id}>
                    <td><code>{p.razorpayOrderId}</code></td>
                    <td>{p.razorpayPaymentId || '—'}</td>
                    <td>{p.productName}</td>
                    <td className="fw-bold num">{formatCurrency(p.amount)}</td>
                    <td>
                      <span
                        className={`badge ${
                          p.status === 'SUCCESS'
                            ? 'bg-success'
                            : p.status === 'PENDING'
                              ? 'bg-warning text-dark'
                              : 'bg-danger'
                        }`}
                      >
                        {p.status}
                      </span>
                    </td>
                    <td className="small text-muted">{new Date(p.updatedAt).toLocaleString()}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}
