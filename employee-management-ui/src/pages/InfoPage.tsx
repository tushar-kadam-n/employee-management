import { PageFrame } from './PageFrame'
export function InfoPage({title,description}:{title:string;description:string}){return <PageFrame title={title}><section className="table-card info-card"><div className="state-panel"><h3>{title} setup</h3><p>{description}</p></div></section></PageFrame>}
