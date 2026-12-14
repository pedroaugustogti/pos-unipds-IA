import { DateTime } from "luxon";
import PropTypes from "prop-types";
import React from "react";
import { formatActivityComment } from "../../../lib/formatActivityComment.js";

/**
 * Pareia logs "Shipment created …" com shipments do pedido (ordem cronológica).
 * @param {Array<{ comment: string, createdAt?: { value?: string } }>} activities
 * @param {Array<{ carrier?: string, carrierName?: string, trackingNumber?: string, createdAt?: { value?: string } }>} shipments
 */
function buildShipmentContextMap(activities, shipments) {
  const sortedShipments = [...(shipments || [])].sort((a, b) => {
    const ta = a?.createdAt?.value
      ? DateTime.fromSQL(a.createdAt.value).toMillis()
      : 0;
    const tb = b?.createdAt?.value
      ? DateTime.fromSQL(b.createdAt.value).toMillis()
      : 0;
    return ta - tb;
  });

  /** @type {Map<number, { trackingNumber?: string|null, carrierName?: string|null }>} */
  const byActivityIndex = new Map();
  let shipIdx = 0;

  activities.forEach((el, index) => {
    if (!/^Shipment created\b/i.test(String(el.comment || ""))) return;
    const ship = sortedShipments[shipIdx];
    shipIdx += 1;
    if (!ship) return;
    byActivityIndex.set(index, {
      trackingNumber: ship.trackingNumber || null,
      carrierName: ship.carrierName || ship.carrier || null,
    });
  });

  return byActivityIndex;
}

export default function Activities({
  order: { activities = [], shipments = [] },
}) {
  const shipmentCtx = buildShipmentContextMap(activities, shipments);
  const dailyActivities = [];

  activities.forEach((element, activityIndex) => {
    const current = dailyActivities[dailyActivities.length - 1];
    const entry = {
      comment: element.comment,
      customerNotified: element.customerNotified,
      time: element.createdAt.time,
      activityIndex,
    };
    if (!current) {
      dailyActivities.push({
        time: element.createdAt.value,
        date: element.createdAt.date,
        activities: [entry],
      });
    } else if (
      DateTime.fromSQL(element.createdAt.value).startOf("day").toMillis() ===
      DateTime.fromSQL(current.time).startOf("day").toMillis()
    ) {
      current.activities.push(entry);
    } else {
      dailyActivities.push({
        date: element.createdAt.date,
        time: element.createdAt.value,
        activities: [entry],
      });
    }
  });

  return (
    <div className="mt-5">
      <h3 className="text-base font-semibold pb-5 border-b border-divider">
        Histórico
      </h3>
      <ul className="relative py-5 mt-5 before:absolute before:content-[''] before:block before:h-full before:w-0.5 before:top-0 before:left-[0.563rem] before:bg-divider">
        {dailyActivities.map((group, i) => (
          <li key={i} className="mt-12 first:mt-0">
            <span className="uppercase pl-7 text-muted-foreground text-sm">
              {group.date}
            </span>
            <ul className="mt-5 space-y-4">
              {group.activities.map((a, k) => {
                const ctx = shipmentCtx.get(a.activityIndex) || {};
                const { title, detail, id, tracking } = formatActivityComment(
                  a.comment,
                  ctx,
                );
                return (
                  <li key={k} className="flex items-start gap-0">
                    <span className="block w-[0.813rem] h-[0.813rem] bg-border rounded-full z-10 border-2 border-background shrink-0 mt-1" />
                    <div className="flex-1 px-6 min-w-0">
                      <span className="block text-sm font-medium leading-snug">
                        {title}
                      </span>
                      {detail ? (
                        <span className="block text-muted-foreground text-xs mt-1 break-words">
                          {detail}
                        </span>
                      ) : null}
                      {tracking ? (
                        <span
                          className="block text-muted-foreground text-xs mt-1 break-all font-mono"
                          title={tracking}
                        >
                          Rastreio: {tracking}
                        </span>
                      ) : null}
                      {id ? (
                        <span
                          className="block text-muted-foreground text-xs mt-1 break-all font-mono"
                          title={id}
                        >
                          ID: {id}
                        </span>
                      ) : null}
                      {parseInt(a.customerNotified, 10) === 1 && (
                        <span className="block text-muted-foreground italic text-xs mt-1">
                          Cliente notificado
                        </span>
                      )}
                    </div>
                    <span className="text-muted-foreground text-sm shrink-0 pt-0.5">
                      {a.time}
                    </span>
                  </li>
                );
              })}
            </ul>
          </li>
        ))}
      </ul>
    </div>
  );
}

Activities.propTypes = {
  order: PropTypes.shape({
    activities: PropTypes.arrayOf(
      PropTypes.shape({
        comment: PropTypes.string,
        customerNotified: PropTypes.number,
        createdAt: PropTypes.shape({
          value: PropTypes.string,
          timezone: PropTypes.string,
          date: PropTypes.string,
          time: PropTypes.string,
        }),
      }),
    ),
    shipments: PropTypes.arrayOf(
      PropTypes.shape({
        carrier: PropTypes.string,
        carrierName: PropTypes.string,
        trackingNumber: PropTypes.string,
        createdAt: PropTypes.shape({
          value: PropTypes.string,
        }),
      }),
    ),
  }).isRequired,
};

export const layout = {
  areaId: "leftSide",
  sortOrder: 30,
};

export const query = `
  query Query {
    order(uuid: getContextValue("orderId")) {
      activities {
        comment
        customerNotified
        createdAt {
          value
          timezone
          date: text(format: "LLL dd")
          time: text(format: "t")
        }
      }
      shipments {
        carrier
        carrierName
        trackingNumber
        createdAt {
          value
        }
      }
    }
  }
`;
