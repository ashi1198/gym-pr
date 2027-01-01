// Only a trusted adapter may supply events. Nothing here processes real charges.
const { z } = require('zod');
const schema = z.object({
  id: z.string().min(1).max(120), paymentId: z.string().min(1).max(100),
  amountPaise: z.number().int().positive(), currency: z.literal('INR'),
  kind: z.enum(['paid', 'refunded', 'failed']),
}).strict();

async function reconcile(db, input) {
  const event = schema.parse(input);
  return db.$transaction(async tx => {
    await tx.$queryRaw`SELECT id FROM "Payment" WHERE id = ${event.paymentId} FOR UPDATE`;
    const order = await tx.payment.findUnique({ where: { id: event.paymentId } });
    if (!order || order.amountPaise !== event.amountPaise || !order.durationDays || !order.planId) {
      throw new Error('Unmatched payment');
    }
    const seen = await tx.paymentEvent.findUnique({ where: { id: event.id } });
    if (seen) {
      if (seen.paymentId !== order.id || seen.kind !== event.kind) throw new Error('Event conflict');
      return order;
    }
    if (order.status === event.kind) return order;
    const refund = event.kind === 'refunded';
    if (order.status !== (refund ? 'paid' : 'pending')) throw new Error('Unexpected payment transition');
    const { gymId, memberId } = order;
    await tx.$queryRaw`SELECT id FROM "Membership" WHERE "gymId" = ${gymId} AND "memberId" = ${memberId} FOR UPDATE`;
    const member = await tx.membership.findUnique({ where: { gymId_memberId: { gymId, memberId } } });
    const changes = { status: event.kind };
    if (event.kind !== 'failed') {
      if (!member || member.planId !== order.planId || member.feePaise !== order.amountPaise ||
          member.status !== 'active') throw new Error('Membership changed');
      if (refund && (!order.grantedEnd || +member.endDate !== +order.grantedEnd)) {
        throw new Error('Manual reconciliation required');
      }
      const endDate = refund ? order.previousEnd :
        new Date(Math.max(Date.now(), +member.endDate || 0) + order.durationDays * 86400000);
      if (!refund) Object.assign(changes, { previousEnd: member.endDate, grantedEnd: endDate, transactionId: event.id });
      await tx.membership.update({ where: { id: member.id }, data: { endDate } });
    }
    await tx.paymentEvent.create({ data: { id: event.id, kind: event.kind, paymentId: order.id } });
    return tx.payment.update({ where: { id: order.id }, data: changes });
  });
}
module.exports = { reconcile };
