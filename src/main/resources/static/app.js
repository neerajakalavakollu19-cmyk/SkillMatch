(() => {
'use strict';
const $ = (selector, root = document) => root.querySelector(selector);
const $$ = (selector, root = document) => [...root.querySelectorAll(selector)];
const esc = (value = '') => String(value ?? '').replace(/[&<>"']/g, character =>
    ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'})[character]);
const human = value => String(value ?? '').toLowerCase().replaceAll('_',' ').replace(/^./, c => c.toUpperCase());
const date = value => value ? new Intl.DateTimeFormat(undefined, {dateStyle:'medium'}).format(new Date(value)) : '';
const time = (value, zone) => value ? new Intl.DateTimeFormat(undefined, {dateStyle:'medium',timeStyle:'short',timeZone:zone}).format(new Date(value)) : '';
const tokenKey = 'skillmatch.token';
const query = new URLSearchParams(location.search);
const content = $('#content');
const modal = $('#modal');
let toastTimer;
let user;

async function api(path, method = 'GET', body) {
    const token = sessionStorage.getItem(tokenKey);
    const headers = new Headers();
    if (token) headers.set('Authorization', 'Bearer ' + token);
    if (body !== undefined && !(body instanceof FormData)) {
        headers.set('Content-Type','application/json');
        body = JSON.stringify(body);
    }
    const response = await fetch('/api' + path, {method, headers, body});
    if (response.status === 401 && content) {
        sessionStorage.removeItem(tokenKey);
        location.replace('/login');
    }
    if (!response.ok) {
        const error = await response.json().catch(() => ({}));
        throw new Error(error.detail || error.message || ({401:'Sign in to continue.',403:'You do not have access to this action.',404:'The record could not be found.'})[response.status] || 'The request could not be completed.');
    }
    if (response.status === 204) return null;
    if (path.startsWith('/files/') && method === 'GET') return response;
    return response.json();
}

function btn(label, style = 'primary', type = 'button', attributes = '') {
    return `<button class="button ${style}" type="${type}" ${attributes}>${esc(label)}</button>`;
}
function link(label, href, style = 'outline') {
    return `<a class="button ${style}" href="${esc(href)}">${esc(label)}</a>`;
}
function badge(status) {
    const kind = ['ACTIVE','OPEN','VERIFIED','SELECTED','COMPLETED','RESOLVED'].includes(status) ? ' good' :
        ['REJECTED','CANCELLED','EXPIRED','PROFILE_INCOMPLETE'].includes(status) ? ' alert' : '';
    return `<span class="badge${kind}">${esc(human(status))}</span>`;
}
const msg = text => `<p class="empty">${esc(text)}</p>`;
const panel = (title, body) => `<section class="panel"><h2>${esc(title)}</h2>${body}</section>`;
const actions = body => `<div class="actions">${body}</div>`;
const workspace = (page = '', params = {}) => '/workspace' + (page ? '/' + page : '') +
    (Object.keys(params).length ? '?' + new URLSearchParams(params) : '');
const sel = (name, label, choices, required = true) => [name,label,choices,required];
const fld = (name, label, type = 'text', required = false) => [name,label,type,required];
const statusOptions = ['APPLIED','UNDER_REVIEW','SHORTLISTED','INTERVIEW_SCHEDULED','INTERVIEW_COMPLETED','SELECTED','REJECTED'];
const employmentOptions = ['FULL_TIME','PART_TIME','CONTRACT','INTERNSHIP'];

function field([name,label,type,required], values = {}) {
    const value = values[name] ?? '';
    const wide = type === 'textarea';
    const attributes = `name="${esc(name)}" ${required ? 'required' : ''}`;
    let input;
    if (Array.isArray(type)) {
        input = `<select ${attributes}>${required ? '' : '<option value="">All</option>'}${type.map(option => {
            const [key,title] = Array.isArray(option) ? option : [option,human(option)];
            return `<option value="${esc(key)}" ${String(key) === String(value) ? 'selected' : ''}>${esc(title)}</option>`;
        }).join('')}</select>`;
    } else if (wide) {
        input = `<textarea ${attributes}>${esc(value)}</textarea>`;
    } else {
        const extras = type === 'password' ? 'autocomplete="current-password"' :
            name === 'email' ? 'autocomplete="email"' :
            type === 'number' ? 'min="0" step="1"' : '';
        input = `<input ${attributes} type="${esc(type)}" value="${esc(value)}" ${extras}>`;
    }
    return `<label class="field${wide ? ' wide' : ''}">${esc(label)}${input}</label>`;
}
const fields = (schema, values) => `<div class="fields">${schema.map(item => field(item,values)).join('')}</div>`;
const feedback = '<div class="form-message notice" role="status"></div>';
function form(id, schema, values, label = 'Save changes') {
    return `<form id="${id}">${fields(schema,values)}${feedback}${btn(label,'primary','submit')}</form>`;
}
const formData = formElement => Object.fromEntries(new FormData(formElement));
function showMessage(target, message, error = false, demoLink) {
    target.textContent = message;
    target.classList.toggle('error',error);
    if (demoLink) {
        const anchor = document.createElement('a');
        anchor.href = demoLink;
        anchor.textContent = 'Open local demo link';
        target.append(' ',anchor);
    }
}
function bindForm(element, onSubmit) {
    element.addEventListener('submit', async event => {
        event.preventDefault();
        const button = event.submitter;
        const error = $('.form-message',element);
        if (button) button.disabled = true;
        try {
            if (error) showMessage(error,'');
            await onSubmit(formData(element),element);
        } catch (failure) {
            if (error) showMessage(error,failure.message,true);
            else toast(failure.message);
        } finally {
            if (button) button.disabled = false;
        }
    });
}
function toast(message) {
    const target = $('#toast');
    if (!target) return;
    clearTimeout(toastTimer);
    target.textContent = message;
    toastTimer = setTimeout(() => target.textContent = '',4200);
}
function dialog(title, schema, values, label, handler) {
    modal.innerHTML = `<div class="dialog-head"><h2>${esc(title)}</h2><button class="icon-button" type="button" aria-label="Close dialog">×</button></div>${form('dialog-form',schema,values,label)}`;
    $('.icon-button',modal).onclick = () => modal.close();
    bindForm($('#dialog-form',modal),async data => {
        await handler(data);
        modal.close();
        await render();
        toast(title + ' · saved');
    });
    modal.showModal();
}
const reason = (required = true) => [fld('reason','Reason','textarea',required)];
function actionButtons(items) {
    return items.map(([name,label,style]) => btn(label,style || 'outline','button',`data-action="${esc(name)}"`)).join('');
}
function bindActions(root, handlers) {
    $$('[data-action]',root).forEach(button => button.onclick = async () => {
        const handler = handlers[button.dataset.action];
        if (!handler) return;
        button.disabled = true;
        try { await handler(button); }
        catch (error) { toast(error.message); }
        finally { button.disabled = false; }
    });
}
async function mutate(path, method, data, message) {
    await api(path,method,data);
    await render();
    toast(message);
}
function accountPage() {
    const target = $('#account-content');
    const mode = document.body.dataset.mode;
    const email = fld('email','Email address','email',true);
    const password = fld('password',mode === 'login' ? 'Password' : 'New password','password',true);
    const registration = [fld('name','Full name','text',true),email,password,
        sel('role','Account type',[['CANDIDATE','Candidate'],['RECRUITER','Recruiter']])];
    const modes = {
        login:['Welcome back','Sign in to your SkillMatch workspace.',[email,password],'Sign in','<a href="/forgot-password">Forgot password?</a><a href="/register">Create an account</a>'],
        register:['Create an account','Choose a role to get started. Use at least 10 characters for your password.',registration,'Create account','<a href="/login">Already registered? Sign in</a>'],
        'forgot-password':['Reset your password','Enter the email associated with your account.',[email],'Send reset link','<a href="/login">Back to sign in</a>'],
        'reset-password':['Choose a new password','Use at least 10 characters.',[password],'Update password','<a href="/login">Back to sign in</a>'],
        verify:['Verify your email','Confirm your email address to finish setting up your account.',[],'Verify email','<a href="/login">Go to sign in</a>']
    };
    if (!(mode in modes)) {
        target.innerHTML = '<h1>Access denied</h1><p>Your account does not have permission to view this page.</p>' + link('Return to workspace','/workspace');
        return;
    }
    const [title,description,schema,label,links] = modes[mode];
    target.innerHTML = `<h1>${title}</h1><p class="muted">${description}</p>${form('account-form',schema,{role:query.get('role')},label)}<div class="account-links">${links}</div>`;
    if (mode !== 'login' && $('input[type=password]',target)) $('input[type=password]',target).autocomplete = 'new-password';
    bindForm($('#account-form'),async (data,element) => {
        const message = $('.form-message',element);
        if (mode === 'login') {
            const result = await api('/auth/login','POST',data);
            sessionStorage.setItem(tokenKey,result.token);
            location.assign('/workspace');
        } else if (mode === 'register') {
            const route = data.role === 'RECRUITER' ? '/recruiters/register' : '/candidates/register';
            const result = await api(route,'POST',data);
            showMessage(message,result.message,false,result.demoLink);
        } else if (mode === 'forgot-password') {
            const result = await api('/auth/forgot','POST',data);
            showMessage(message,result.message,false,result.demoLink);
        } else {
            const token = query.get('token');
            if (!token) throw new Error('Open the link from your email to continue.');
            await api(mode === 'verify' ? '/auth/verify' : '/auth/reset','POST',{...data,token});
            showMessage(message,mode === 'verify' ? 'Email verified. You can now sign in or return to your workspace.' : 'Password updated. You can now sign in.');
        }
    });
}

const navigation = {
    CANDIDATE:[['','Overview','◫'],['profile','My profile','◎'],['resume','Resume & files','▤'],['jobs','Explore jobs','⌕'],['saved','Saved jobs','◇'],['applications','Applications','▣'],['interviews','Interviews','◷'],['notifications','Notifications','◉']],
    RECRUITER:[['','Overview','◫'],['companies','Company profile','▧'],['manage-jobs','My jobs','▤'],['applications','Applicants','◎'],['interviews','Interviews','◷'],['reports','Reports','▥'],['notifications','Notifications','◉']],
    ADMIN:[['','Overview','◫'],['candidates','Candidates','◎'],['recruiters','Recruiters','◇'],['companies','Companies','▧'],['manage-jobs','Job moderation','▤'],['applications','Applications','▣'],['flags','Reported content','⚑'],['reports','Reports','▥'],['audit','Audit log','◷'],['notifications','Notifications','◉']]
};
const [page = '',id] = location.pathname.split('/').slice(2);
const isAdmin = () => user.role === 'ADMIN';
const recruiter = () => user.role === 'RECRUITER';
const candidate = () => user.role === 'CANDIDATE';
function nav() {
    const active = ({job:'jobs','job-edit':'manage-jobs',application:'applications',company:'companies'})[page] ?? page;
    $('#navigation').innerHTML = navigation[user.role].map(([route,label,icon]) =>
        `<a class="side-link" href="${workspace(route)}" ${active === route ? 'aria-current="page"' : ''}><span class="side-icon" aria-hidden="true">${icon}</span>${label}</a>`).join('');
    $('#role-label').textContent = human(user.role).toUpperCase() + ' WORKSPACE';
    $('#breadcrumb').textContent = navigation[user.role].find(item => item[0] === active)?.[1] || 'Workspace';
    $('#identity').innerHTML = `<div class="identity"><span class="avatar">${esc(user.name.slice(0,1).toUpperCase())}</span><span>${esc(user.name)}</span></div>`;
}
function top(title, description, extra = '') {
    return `<div class="page-top"><div><h1>${esc(title)}</h1>${description ? `<p>${esc(description)}</p>` : ''}</div>${extra}</div>`;
}
function bars(data) {
    const rows = Object.entries(data);
    if (!rows.length) return msg('No activity recorded yet.');
    const max = Math.max(1,...rows.map(([,value]) => value));
    return `<ul class="bars">${rows.map(([label,value]) =>
        `<li><span>${esc(label.includes('_') ? human(label) : label)}</span><progress max="${max}" value="${value}" aria-label="${esc(label)}"></progress><strong>${value}</strong></li>`).join('')}</ul>`;
}
function table(labels, rows, empty = 'No records found.') {
    if (!rows.length) return msg(empty);
    return `<div class="table-wrap"><table><thead><tr>${labels.map(label => `<th scope="col">${esc(label)}</th>`).join('')}</tr></thead><tbody>
        ${rows.map(row => '<tr>' + row.map(cell => `<td>${cell}</td>`).join('') + '</tr>').join('')}</tbody></table></div>`;
}
function pagination(result) {
    if (result.pages < 2) return '';
    function url(index) {
        const params = Object.fromEntries(query);
        return workspace(page,{...params,page:index});
    }
    return `<nav class="pagination" aria-label="Pagination">${result.page ? link('Previous',url(result.page-1)) : ''}
        <span>Page ${result.page+1} of ${result.pages}</span>${result.page+1 < result.pages ? link('Next',url(result.page+1)) : ''}</nav>`;
}
function checklist(profile) {
    return `<div class="record"><strong>Application readiness</strong>${badge(profile.state)}</div><ul class="checks">
      ${Object.entries(profile.checklist).map(([label,checked]) => `<li class="${checked?'done':'missing'}">${checked?'✓':'○'} ${esc(label)}</li>`).join('')}</ul>
      <p class="muted">Projects and professional links are optional.</p>${actions(
        profile.state === 'ACTIVE' ? actionButtons([['deactivate','Deactivate availability']]) :
        Object.values(profile.checklist).every(Boolean) ? actionButtons([['activate','Activate applications','primary']]) :
        link('Complete profile',workspace('profile')) + link('Upload resume',workspace('resume')))}</div>`;
}
function verification() {
    return user.verified ? '' : `<div class="notice"><strong>Verify your email to unlock account actions.</strong> ${btn('Resend verification','outline','button','data-action="verify"')} <span id="verify-result"></span></div>`;
}
function bindReadiness() {
    bindActions(content,{
        activate:() => mutate('/candidates/activate','POST',undefined,'Application availability activated.'),
        deactivate:() => mutate('/candidates/deactivate','POST',undefined,'Application availability deactivated.'),
        verify:async () => {
            const result = await api('/auth/resend','POST');
            showMessage($('#verify-result'),result.message,false,result.demoLink);
        }
    });
}
async function dashboard() {
    const data = await api('/dashboard');
    const profile = candidate() ? await api('/candidates/profile') : null;
    const roleDescription = candidate() ? 'Manage your career profile and follow your applications.' :
        recruiter() ? 'Manage job postings and follow your hiring pipeline.' : 'Review platform activity, verification, and moderation.';
    const metrics = Object.entries(data.metrics).map(([label,value]) => `<div class="metric"><small>${esc(label)}</small><strong>${value}</strong></div>`).join('');
    const recent = data.recent.map(a => `<div class="record"><div><a href="${workspace('application/'+a.id)}">${esc(a.title)}</a><small>${esc(candidate() ? a.company : a.candidate)} · ${date(a.created)}</small></div>${badge(a.status)}</div>`).join('');
    const upcoming = data.interviews.map(i => `<div class="record"><a href="${workspace('application/'+i.applicationId)}">${esc(i.title)}</a><small>${esc(time(i.starts,i.zone))}</small></div>`).join('');
    content.innerHTML = `<section class="dashboard-intro"><div class="eyebrow">${esc(human(user.role).toUpperCase())} OVERVIEW</div><h1>Welcome, ${esc(user.name.split(' ')[0])}.</h1><p>${roleDescription}</p></section>
      ${verification()}<div class="metrics">${metrics}</div><div class="two">${panel('Application pipeline',bars(data.statuses))}
      ${profile ? panel('Readiness checklist',checklist(profile)) : panel('Scheduled interviews',upcoming || msg('No interviews scheduled.'))}</div>
      ${panel('Recent applications',recent || msg('Applications will appear here as soon as they are submitted.'))}
      ${recruiter() ? panel('Applicants by job',bars(data.jobPerformance)) : ''}`;
    bindReadiness();
}
const profileFields = [
    fld('name','Full name','text',true),fld('phone','Phone','tel'),fld('city','City'),fld('state','State'),
    fld('address','Address'),sel('careerStage','Career stage',['FRESHER','EXPERIENCED']),
    fld('years','Years of experience','number',true),fld('locationPreference','Preferred job location'),
    fld('linkedin','LinkedIn URL','url'),fld('github','GitHub URL','url'),fld('leetcode','LeetCode URL','url')
];
const experience = [fld('company','Organization','text',true),fld('position','Role','text',true),fld('start','Start date','date'),
    fld('end','End date','date'),fld('description','Details','textarea')];
const sections = {
    education:['Education',[fld('qualification','Qualification','text',true),fld('college','College','text',true),fld('university','University'),
        fld('branch','Branch'),fld('year','Graduation year'),fld('grade','Percentage or CGPA')]],
    experience:['Work experience',experience],
    skills:['Skills',[fld('name','Skill name','text',true),sel('type','Type',['TECHNICAL','SOFT']),
        sel('proficiency','Proficiency',['BEGINNER','INTERMEDIATE','ADVANCED']),fld('evidence','Evidence or source')]],
    projects:['Projects',[fld('title','Title','text',true),fld('technologies','Technologies'),fld('description','Description','textarea',true),
        fld('contribution','Personal contribution','textarea'),fld('link','Project link','url')]],
    internships:['Internships',experience],
    certifications:['Certifications',[fld('title','Title','text',true),fld('issuer','Issuer','text',true),fld('year','Year'),
        fld('description','Description','textarea')]]
};
function fieldset(key, record) {
    return `<fieldset><legend>${esc(sections[key][0])} entry</legend>${key === "projects" ? `<input type="hidden" name="id" value="${esc(record.id)}">` : ""}${fields(sections[key][1],record)}${btn('Remove','outline','button','data-remove')}</fieldset>`;
}
async function profilePage() {
    const profile = await api('/candidates/profile');
    const details = profile.details;
    const editors = Object.entries(sections).map(([key,[title]]) => panel(title,
        `<div data-section="${key}">${(details[key] || []).map(row => fieldset(key,row)).join('')}</div>${btn('Add entry','outline','button',`data-add="${key}"`)}`)).join('');
    content.innerHTML = top('My profile','Manage the information recruiters can see when you apply.') + verification() +
        panel('Readiness checklist',checklist(profile)) +
        `<form id="profile-form">${panel('Personal and professional details',fields(profileFields,{years:0,...details,name:profile.account.name}))}
        ${editors}${feedback}${btn('Save profile','primary','submit')}</form>`;
    bindReadiness();
    const editor = $('#profile-form');
    editor.addEventListener('click',event => {
        const button = event.target.closest('button');
        if (button?.hasAttribute('data-remove')) button.closest('fieldset').remove();
        if (button?.dataset.add) {
            const section = $('[data-section="'+button.dataset.add+'"]',editor);
            section.insertAdjacentHTML('beforeend',fieldset(button.dataset.add,{}));
            $('input,select,textarea',section.lastElementChild)?.focus();
        }
    });
    bindForm(editor,async (_,element) => {
        const read = root => Object.fromEntries($$('input,select,textarea',root).map(input => [input.name,input.value]));
        const data = read($('.panel',element));
        for (const key of Object.keys(sections)) data[key] = $$('fieldset',$('[data-section="'+key+'"]',element)).map(read);
        await api('/candidates/profile','PUT',data);
        user = await api('/auth/me');
        nav();
        await render();
        toast('Profile saved.');
    });
}
async function fetchFile(id, preview = false, knownName = 'download') {
    const popup = preview ? window.open('about:blank','_blank') : null;
    try {
        if (popup) popup.opener = null;
        const response = await api('/files/'+id+'?preview='+preview);
        const blob = await response.blob();
        const objectUrl = URL.createObjectURL(blob);
        if (popup) popup.location.replace(objectUrl);
        else {
            const anchor = document.createElement('a');
            anchor.href = objectUrl;
            const filename = response.headers.get('Content-Disposition')?.match(/filename\*=UTF-8''([^;]+)/i)?.[1];
            anchor.download = filename ? decodeURIComponent(filename) : knownName;
            document.body.append(anchor);
            anchor.click();
            anchor.remove();
        }
        setTimeout(() => URL.revokeObjectURL(objectUrl),60000);
    } catch (error) {
        popup?.close();
        toast(error.message);
    }
}
function fileButtons(file) {
    return (file.type.includes('pdf') || file.type.includes('wordprocessingml') || file.type.startsWith('image/') ?
        btn('Preview','outline','button',`data-file="${file.id}" data-preview="true"`) : '') +
        btn('Download','outline','button',`data-file="${file.id}" data-filename="${esc(file.name)}"`);
}
function bindFiles() {
    $$('[data-file]',content).forEach(button => button.onclick = () =>
        fetchFile(button.dataset.file,button.dataset.preview === 'true',button.dataset.filename));
}
function uploads(purpose, rows, title, subject = null, allowed = true, projects = []) {
    const accept = purpose === 'photo' ? '.png,.jpg,.jpeg' : purpose === 'resume' ? '.pdf,.docx' : '.pdf,.docx,.png,.jpg,.jpeg';
    const upload = allowed ? `<form class="upload stack" data-purpose="${purpose}" data-subject="${subject ?? ''}">
        ${purpose === "project" ? field(sel("projectId","Portfolio project",projects.map(p => [p.id,p.title]))) : ""}<label class="field">Choose file <input type="file" name="file" accept="${accept}" required></label>
        ${feedback}<div>${btn('Upload file','primary','submit')}</div></form>` : '';
    const files = rows.map((file,index) => `<div class="record"><div><strong>${esc(file.name)}</strong><small>${date(file.created)}${purpose === 'resume' && index === 0 ? ' · Current resume' : ''}</small></div>${actions(fileButtons(file))}</div>`).join('');
    return panel(title,upload + (files || msg('No files uploaded.')));
}
function bindUploads() {
    $$('.upload',content).forEach(element => bindForm(element,async (_,formElement) => {
        const params = new URLSearchParams({purpose:formElement.dataset.purpose});
        const subject = formElement.dataset.subject || $('[name=projectId]',formElement)?.value;
        if (subject) params.set('subject',subject);
        await api('/files?'+params,'POST',new FormData(formElement));
        await render();
        toast('File uploaded.');
    }));
    bindFiles();
}
async function resumePage() {
    const [resumes,photos,attachments,profile] = await Promise.all([...['resume','photo','project'].map(kind => api('/files?purpose='+kind)),api('/candidates/profile')]);
    const projects = (profile.details.projects || []).filter(project => project.id);
    content.innerHTML = top('Resume & files','Upload a PDF or DOCX resume and manage your profile and portfolio files.') +
        verification() + uploads('resume',resumes,'Resume versions',null,user.verified) +
        `<div class="two">${uploads('photo',photos,'Profile photo',null,user.verified)}${uploads('project',attachments,'Portfolio attachments',null,user.verified && projects.length > 0,projects)}</div>`;
    bindUploads();
    bindReadiness();
}
const jobFilters = [fld('title','Job title'),fld('skill','Skill'),fld('location','Location'),sel('employment','Employment type',employmentOptions,false),
    fld('experience','Years of experience','number'),fld('salaryMin','Minimum salary','number'),fld('salaryMax','Maximum salary','number')];
function filterForm(schema) {
    return `<form id="filters" class="panel filters" method="get">${fields(schema,Object.fromEntries(query))}${actions(btn('Apply filters','primary','submit') + link('Clear',workspace(page)))}</form>`;
}
function jobCard(job) {
    return `<article class="tile">${badge(job.status)}<h3><a href="${workspace('job/'+job.id)}">${esc(job.title)}</a></h3>
        <p>${esc(job.company)} · ${esc(job.location)}</p><p>${esc(human(job.employment))} · ${job.experienceMin}–${job.experienceMax} years</p>
        <div class="tag-list">${job.details.skills.slice(0,4).map(skill => `<span class="badge">${esc(skill)}</span>`).join('')}</div>
        ${link('View job',workspace('job/'+job.id))}</article>`;
}
async function browse() {
    const saved = page === 'saved';
    const data = await api(saved ? '/candidates/saved' : '/jobs?'+query);
    const jobs = saved ? data : data.items;
    content.innerHTML = top(saved?'Saved jobs':'Explore jobs',saved?'Revisit positions you have bookmarked.':'Find open, approved jobs and compare your skills.') +
        (saved ? '' : filterForm(jobFilters)) + (jobs.length ? `<div class="tile-grid">${jobs.map(jobCard).join('')}</div>` : panel('Jobs',msg('No jobs found.'))) +
        (saved ? '' : pagination(data));
}
const facts = values => Object.entries(values).filter(([,value]) => value !== undefined && value !== null && value !== '').map(([label,value]) =>
    `<div class="record"><strong>${esc(label)}</strong><span class="preline">${esc(value)}</span></div>`).join('');
function jobDetails(job) {
    return panel('Job description',`<p class="preline">${esc(job.details.description)}</p><h3>Responsibilities</h3><p class="preline">${esc(job.details.responsibilities)}</p>`) +
        panel('Eligibility and details',facts({'Employment':human(job.employment),'Experience':`${job.experienceMin}–${job.experienceMax} years`,
            'Salary range':`${job.salaryMin.toLocaleString()}–${job.salaryMax.toLocaleString()}`,'Vacancies':job.vacancies,'Deadline (UTC)':job.deadline,
            'Education':job.details.education,'Required skills':job.details.skills.join(', '),'Review reason':job.reason}));
}
function skillMatch(match, evaluation = false) {
    return panel(evaluation ? 'Applicant evaluation' : 'Skill gap analysis',
        `<p><strong>${match.score}%</strong> required-skill coverage · ${esc(match.evidence)}</p>
        <progress value="${match.score}" max="100" aria-label="Required-skill coverage"></progress>
        ${facts({'Matched skills':match.matched.join(', ') || 'None','Missing skills':match.missing.join(', ') || 'None'})}
        ${evaluation ? `<h3>Evaluation · ${match.evaluation}/100</h3>${facts(match.components)}` : ''}
        ${match.suggestions.length ? `<h3>Learning actions</h3><ul>${match.suggestions.map(suggestion => '<li>'+esc(suggestion)+'</li>').join('')}</ul>` : ''}`);
}
async function jobPage() {
    const job = await api('/jobs/'+id);
    if (!candidate()) {
        content.innerHTML = top(job.title,job.company+' · '+job.location,badge(job.status)) + jobDetails(job);
        return;
    }
    const [match,saved,profile] = await Promise.all([api('/candidates/match/'+id),api('/candidates/saved'),api('/candidates/profile')]);
    const bookmark = saved.some(j => j.id === job.id);
    content.innerHTML = top(job.title,job.company+' · '+job.location,badge(job.status)) +
        panel('Application',actions((job.open && profile.state === 'ACTIVE' ? btn('Apply now','primary','button','data-action="apply"') :
            job.open ? link('Check application readiness',workspace()) : '') +
            (job.open || bookmark ? actionButtons([['bookmark',bookmark?'Remove saved job':'Save job']]) : '') +
            (job.open ? actionButtons([['flag','Report job']]) : ''))) +
        `<div class="two"><div>${jobDetails(job)}</div>${skillMatch(match)}</div>`;
    bindActions(content,{
        apply:() => dialog('Submit application',[],{},'Confirm application',async () => {
            const result = await api('/applications','POST',{jobId:job.id});
            location.assign(workspace('application/'+result.id));
        }),
        bookmark:async () => {
            await api('/candidates/saved/'+id,bookmark?'DELETE':'PUT');
            if (!job.open) location.assign(workspace('saved'));
            else { await render(); toast(bookmark?'Bookmark removed.':'Job saved.'); }
        },
        flag:() => dialog('Report job',reason(),{},'Send report',data => api('/candidates/report/'+id,'POST',data))
    });
}
const companyFields = [fld('name','Company name','text',true),fld('industry','Industry','text',true),fld('location','Location','text',true),
    fld('website','Company website','url'),fld('logo','Company logo URL','url'),fld('phone','Recruiter phone','tel',true),
    fld('designation','Recruiter designation','text',true),fld('linkedin','Recruiter LinkedIn','url'),fld('github','Recruiter GitHub','url'),
    fld('description','Company description','textarea',true),fld('evidence','Verification details','textarea')];
async function companiesPage() {
    const companies = await api(isAdmin()?'/admin/companies':'/recruiter/companies');
    content.innerHTML = top(isAdmin()?'Companies':'Company profile','Review company details and verification status.',
        recruiter()?btn('Add company','primary','button','data-action="create"'):'') +
        verification() + panel('Companies',table(['Name','Industry','Location','Status',''],companies.map(c =>
            [esc(c.name),esc(c.details.industry),esc(c.details.location),badge(c.status),link('Open',workspace('company/'+c.id))])));
    bindReadiness();
    bindActions(content,{create:() => dialog('Add company',companyFields,{},'Save company',data => api('/recruiter/companies','POST',data))});
}
async function companyPage() {
    const path = isAdmin()?'/admin/companies':'/recruiter/companies';
    const companies = await api(path);
    const c = companies.find(item => String(item.id) === id);
    if (!c) throw new Error('Company not found.');
    const docs = await api('/files?purpose=company&subject='+id);
    const editable = recruiter() && ['DRAFT','REJECTED'].includes(c.status);
    const controls = recruiter() ? (
        actionButtons([['edit','Edit company']]) + (editable ? actionButtons([['submit','Submit for verification','primary']]) : '')
    ) : c.status === 'PENDING' ? actionButtons([['verify','Verify company','primary'],['reject','Reject']]) : '';
    content.innerHTML = top(c.name,c.details.industry+' · '+c.details.location,badge(c.status)) +
        panel('Company and recruiter',facts({'Owner':c.owner,'Company description':c.details.description,'Website':c.details.website,
            'Recruiter phone':c.details.phone,'Designation':c.details.designation,'LinkedIn':c.details.linkedin,'GitHub':c.details.github,
            'Supporting details':c.details.evidence,'Reviewed':date(c.reviewed),'Reviewer':c.reviewer,'Reason':c.reason}) + actions(controls)) +
        uploads('company',docs,'Supporting documents',id,editable && user.verified);
    bindUploads();
    bindActions(content,{
        edit:() => dialog('Edit company',companyFields,{...c.details,name:c.name},'Save company',data => api(path+'/'+id,'PUT',data)),
        submit:() => mutate(path+'/'+id+'/submit','POST',undefined,'Company submitted for verification.'),
        verify:() => dialog('Verify company',reason(false),{},'Confirm verification',data => api(path+'/'+id+'/verify','PATCH',data)),
        reject:() => dialog('Reject company',reason(),{},'Submit decision',data => api(path+'/'+id+'/reject','PATCH',data))
    });
}
async function manageJobs() {
    const path = isAdmin()?'/admin/jobs':'/recruiter/jobs';
    const postings = await api(path);
    const filter = query.get('status');
    const filtered = postings.filter(j => !filter || j.status === filter);
    content.innerHTML = top(isAdmin()?'Job moderation':'My jobs',isAdmin()?'Review, approve, and manage platform postings.':'Draft, submit, and publish roles.',
        recruiter()?link('Create job',workspace('job-edit'),'primary'):'') + filterForm([sel('status','Status',['DRAFT','PENDING','APPROVED','OPEN','EXPIRED','PAUSED','CLOSED','REJECTED'],false)]) +
        panel('Job postings',table(['Role','Company','Status','Deadline',''],filtered.map(j => [
            esc(j.title),esc(j.company),badge(j.status),esc(j.deadline),link('Manage',workspace('job-edit/'+j.id))
        ])));
}
function jobSchema(companies) {
    return [fld('title','Job title','text',true),sel('companyId','Company',companies.map(c => [c.id,c.name+' · '+human(c.status)])),
        fld('location','Location','text',true),sel('employment','Employment type',employmentOptions),
        fld('experienceMin','Minimum experience (years)','number',true),fld('experienceMax','Maximum experience (years)','number',true),
        fld('salaryMin','Minimum annual salary','number',true),fld('salaryMax','Maximum annual salary','number',true),
        fld('vacancies','Vacancies','number',true),fld('deadline','Application deadline (UTC)','date',true),fld('education','Required qualification'),
        fld('skills','Required skills, comma separated','text',true),fld('description','Job description','textarea',true),
        fld('responsibilities','Responsibilities','textarea',true)];
}
async function jobEdit() {
    const job = id ? await api('/jobs/'+id) : null;
    const editable = recruiter() && (!job || ['DRAFT','REJECTED'].includes(job.status));
    const companies = editable ? await api('/recruiter/companies') : [];
    const options = [];
    if (job) {
        if (recruiter()) {
            if (['DRAFT','REJECTED'].includes(job.status)) options.push(['submit','Submit for review','primary']);
            if (['APPROVED','PAUSED'].includes(job.status)) options.push(['publish','Publish job','primary']);
            if (job.status === 'OPEN') options.push(['deactivate','Pause job']);
            if (['OPEN','PAUSED','APPROVED'].includes(job.status)) options.push(['close','Close job']);
        } else if (isAdmin()) {
            if (job.status === 'PENDING') options.push(['approve','Approve job','primary'],['reject','Reject job']);
            if (['OPEN','APPROVED','PAUSED'].includes(job.status)) options.push(['deactivate','Deactivate job']);
        }
    }
    const initial = job ? {...job,...job.details,skills:job.details.skills.join(', ')} :
        {experienceMin:0,experienceMax:0,salaryMin:0,salaryMax:0,vacancies:1};
    content.innerHTML = top(job?job.title:'Create job',job?job.company:'Create a draft before submitting a job for review.',job?badge(job.status):'') +
        (editable && companies.length ? panel('Posting details',form('job-form',jobSchema(companies),initial,job?'Save draft':'Create draft')) :
        job ? jobDetails(job) : panel('Company required',link('Create company',workspace('companies'),'primary'))) +
        (job && options.length ? panel('Publishing workflow',actions(actionButtons(options))) : '');
    const editor = $('#job-form');
    if (editor) bindForm(editor,async data => {
        const saved = await api(job?'/recruiter/jobs/'+id:'/jobs',job?'PUT':'POST',data);
        if (!job) location.assign(workspace('job-edit/'+saved.id));
        else { await render(); toast('Job saved.'); }
    });
    bindActions(content,Object.fromEntries(options.map(([name,label]) => [name,() => {
        const route = (isAdmin()?'/admin/jobs/':'/recruiter/jobs/') + id + '/' + name;
        const required = name === 'reject' || (name === 'deactivate' && isAdmin());
        dialog(label,required || isAdmin() ? reason(required) : [],{},'Confirm',data => api(route,isAdmin()?'PATCH':'POST',data));
    }])));
}
async function applications() {
    const filters = [sel('status','Status',statusOptions,false)];
    if (recruiter()) {
        const jobs = await api('/recruiter/jobs');
        filters.push(sel('jobId','Job',jobs.map(j => [j.id,j.title]),false));
    }
    const result = await api((recruiter()?'/recruiter/applicants':'/applications')+'?'+query);
    content.innerHTML = top(recruiter()?'Applicants':'Applications','Review application progress and status history.') +
        filterForm(filters) + panel('Application activity',table(['Job',candidate()?'Company':'Candidate','Status','Submitted',''],
            result.items.map(a => [esc(a.title),esc(candidate()?a.company:a.candidate),badge(a.status),date(a.created),
            link('Open',workspace('application/'+a.id))]))) + pagination(result);
}
function safeLink(value) {
    return value && /^https?:\/\//i.test(value) ? `<a class="text-link" href="${esc(value)}" target="_blank" rel="noopener noreferrer">${esc(value)}</a>` : esc(value);
}
function candidateDetails(profile, application) {
    const d = profile.details;
    const records = Object.entries(sections).map(([key,[label,schema]]) => {
        const html = (d[key] || []).map(entry => `<div class="record"><div>${schema.filter(([name]) => entry[name]).map(([name,title,type]) =>
            `<div><strong>${esc(title)}:</strong> ${type==='url' ? safeLink(entry[name]) : esc(entry[name])}</div>`).join('')}${key === 'projects' ? actions((application.portfolioFiles || []).filter(file => file.subject === entry.id)
            .map(file => '<div>'+esc(file.name)+' '+fileButtons(file)+'</div>').join('')) : ''}</div></div>`).join('');
        return html ? panel(label,html) : '';
    }).join('');
    return panel('Candidate profile',facts({'Email':profile.account.email,'Phone':d.phone,'City':d.city,'State':d.state,
        'Experience (years)':d.years,'Career stage':human(d.careerStage),'Location preference':d.locationPreference}) +
        actions(['linkedin','github','leetcode'].filter(key => d[key]).map(key => safeLink(d[key])).join('')) +
        (application.resume ? actions(fileButtons(application.resume)) : '') +
        (application.photo ? actions(esc('Profile photo') + fileButtons(application.photo)) : '')) + records;
}
const interviewFields = [fld('time','Local date and time','datetime-local',true),fld('zone','IANA time zone, e.g. Europe/London','text',true),
    sel('mode','Interview mode',['VIRTUAL','IN_PERSON','PHONE']),fld('venue','Meeting link, venue, or phone number','text',true),
    fld('instructions','Instructions','textarea')];
const browserZone = Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC';
function localInput(instant, zone) {
    const parts = new Intl.DateTimeFormat('en-GB',{timeZone:zone,year:'numeric',month:'2-digit',day:'2-digit',
        hour:'2-digit',minute:'2-digit',hourCycle:'h23'}).formatToParts(new Date(instant));
    const labels = Object.fromEntries(parts.map(({type,value}) => [type,value]));
    return `${labels.year}-${labels.month}-${labels.day}T${labels.hour}:${labels.minute}`;
}
function interviewRecord(i, controls) {
    return `<div class="record"><div><strong>${esc(time(i.starts,i.zone))}</strong><small>${esc(i.zone)} · ${esc(human(i.mode))}</small></div>${badge(i.status)}</div>
        <div class="record"><strong>Meeting details</strong><span>${safeLink(i.venue)}</span></div>${facts({'Instructions':i.instructions,'Reason':i.reason,'Feedback':i.feedback})}${controls ? actions(controls) : ''}`;
}
async function applicationPage() {
    const a = await api('/applications/'+id);
    const history = table(['Status','Changed by','Date','Reason'],a.history.map(h => [badge(h.to),esc(h.actor),esc(time(h.created)),esc(h.reason || '—')]));
    const canSchedule = recruiter() && ['SHORTLISTED','INTERVIEW_COMPLETED'].includes(a.status);
    const interviewPanels = (a.interviews || []).map(i => {
        const controls = recruiter() ? i.status === 'SCHEDULED' ? actionButtons([
            ['reschedule-'+i.id,'Reschedule'],['cancel-'+i.id,'Cancel'],...(new Date(i.starts) <= new Date() ? [['complete-'+i.id,'Complete','primary']] : [])
        ]) : i.status === 'COMPLETED' ? actionButtons([['feedback-'+i.id,'Record feedback']]) : '' : '';
        return panel('Interview',interviewRecord(i,controls));
    }).join('');
    const controls = recruiter() ? actions((a.transitions.length ? actionButtons([['change','Update status','primary']]) : '') +
        (canSchedule ? actionButtons([['schedule','Schedule interview']]) : '')) : '';
    content.innerHTML = top(a.title,(candidate()?a.company:a.candidate)+' · Applied '+date(a.created),badge(a.status)) +
        panel('Application timeline',history+controls) + interviewPanels +
        (recruiter() ? `<div class="two"><div>${candidateDetails(a.profile,a)}</div><div>${skillMatch(a.match,true)}</div></div>` : '');
    bindFiles();
    if (!recruiter()) return;
    const route = '/recruiter/applicants/'+id+'/interviews';
    const handlers = {
        change:() => dialog('Update application status',[sel('status','New status',a.transitions),...reason(false)],{},'Save status',
            data => api('/applications/'+id+'/status','PATCH',data)),
        schedule:() => dialog('Schedule interview',interviewFields,{zone:browserZone},'Schedule',data => api(route,'POST',data))
    };
    for (const i of (a.interviews || [])) {
        const update = (action,data) => api(route+'/'+i.id+'/'+action,'PATCH',data);
        handlers['reschedule-'+i.id] = () => dialog('Reschedule interview',[...interviewFields,...reason()],
            {...i,time:localInput(i.starts,i.zone)},'Reschedule',data => update('reschedule',data));
        handlers['cancel-'+i.id] = () => dialog('Cancel interview',reason(),{},'Cancel interview',data => update('cancel',data));
        handlers['complete-'+i.id] = () => dialog('Complete interview',[fld('feedback','Interviewer feedback','textarea')],{},'Mark completed',data => update('complete',data));
        handlers['feedback-'+i.id] = () => dialog('Record feedback',[fld('feedback','Interviewer feedback','textarea',true)],i,'Save feedback',data => update('feedback',data));
    }
    bindActions(content,handlers);
}
async function interviewPage() {
    const rows = await api('/interviews');
    content.innerHTML = top('Interviews','Track scheduled and past meetings.') + (rows.length ? `<div class="two">${rows.map(i =>
        panel(i.title,interviewRecord(i,link('Open application',workspace('application/'+i.applicationId))))).join('')}</div>` : panel('Interview calendar',msg('No interviews found.')));
}
async function notifications() {
    const rows = await api('/notifications');
    content.innerHTML = top('Notifications','Stay current on hiring and account activity.') + panel('Inbox',rows.map(n =>
        `<div class="record"><div><strong>${esc(n.message)}</strong><small>${esc(time(n.created))}</small></div>
        ${n.seen ? '<small>Read</small>' : btn('Mark as read','outline','button',`data-notice="${n.id}"`)}</div>`).join('') || msg('No notifications yet.'));
    $$('[data-notice]',content).forEach(button => button.onclick = async () => {
        try { await mutate('/notifications/'+button.dataset.notice,'PATCH',undefined,'Notification marked as read.'); }
        catch (error) { toast(error.message); }
    });
}
async function accounts() {
    const result = await api('/admin/'+page+'?'+query);
    content.innerHTML = top(page === 'candidates'?'Candidates':'Recruiters','Search and manage account access.') +
        filterForm([fld('q','Name or email')]) + panel('Accounts',table(['Name','Email','Verified','Access','Registered',''],result.items.map(a =>
            [esc(a.name),esc(a.email),a.verified?'Verified':'Pending',badge(a.enabled?'ACTIVE':'DEACTIVATED'),date(a.created),
            btn(a.enabled?'Deactivate':'Activate','outline','button',`data-account="${a.id}" data-enable="${!a.enabled}"`)]))) + pagination(result);
    $$('[data-account]',content).forEach(button => button.onclick = () => {
        const enable = button.dataset.enable === 'true';
        dialog(enable?'Activate account':'Deactivate account',reason(),{},'Save account status',data =>
            api('/admin/accounts/'+button.dataset.account,'PATCH',{...data,status:enable?'ENABLE':'DISABLE'}));
    });
}
async function reports() {
    const data = await api((isAdmin()?'/admin':'/recruiter')+'/reports');
    content.innerHTML = top('Reports','Review recruitment trends and hiring outcomes.',btn('Export CSV','outline','button','data-action="export"')) +
        `<div class="two">${Object.entries(data).map(([title,series]) => panel(title,bars(series))).join('')}</div>`;
    bindActions(content,{export:() => {
        const csv = value => '"' + String(value).replace(/^[=+@\-\t\r]/,"'$&").replaceAll('"','""') + '"';
        const rows = Object.entries(data).flatMap(([group,series]) => Object.entries(series).map(([label,value]) => [group,label,value].map(csv).join(',')));
        const objectUrl = URL.createObjectURL(new Blob(['Report,Category,Count\r\n'+rows.join('\r\n')],{type:'text/csv;charset=utf-8'}));
        const anchor = document.createElement('a');
        anchor.href = objectUrl;
        anchor.download = 'skillmatch-report.csv';
        anchor.click();
        setTimeout(() => URL.revokeObjectURL(objectUrl),2000);
    }});
}
async function audit() {
    const data = await api('/admin/audit?'+query);
    content.innerHTML = top('Audit log','Review sensitive administrative and recruitment activity.') + panel('Activity history',
        table(['Event','Actor','Record','Reason','Timestamp'],data.items.map(a =>
            [esc(human(a.action)),esc(a.actor),esc(a.type+' #'+a.subjectId),esc(a.reason || '—'),esc(time(a.created))]))) + pagination(data);
}
async function flags() {
    const data = await api('/admin/flags');
    content.innerHTML = top('Reported content','Investigate reports submitted by candidates.') + panel('Job reports',
        table(['Job','Report','Status','Resolution',''],data.map(r => [
            `<a class="text-link" href="${workspace('job-edit/'+r.jobId)}">${esc(r.title)}</a>`,esc(r.reason),badge(r.status),esc(r.resolution || '—'),
            r.status==='OPEN'?btn('Resolve','outline','button',`data-resolve="${r.id}"`):''
        ])));
    $$('[data-resolve]',content).forEach(button => button.onclick = () =>
        dialog('Resolve report',reason(),{},'Record resolution',data => api('/admin/flags/'+button.dataset.resolve,'PATCH',data)));
}
const pages = {'':dashboard,profile:profilePage,resume:resumePage,jobs:browse,saved:browse,job:jobPage,
    applications,application:applicationPage,interviews:interviewPage,notifications,companies:companiesPage,company:companyPage,
    'manage-jobs':manageJobs,'job-edit':jobEdit,candidates:accounts,recruiters:accounts,reports,audit,flags};
async function render() {
    const allowed = navigation[user.role].map(([route]) => route).concat(candidate()?['job']:['company','job-edit','job'],['application']);
    if (!allowed.includes(page) || typeof pages[page] !== 'function') {
        content.innerHTML = top('Access denied','This page is unavailable for your account.',link('Back to overview',workspace()));
        return;
    }
    try {
        await pages[page]();
        document.title = ($('h1',content)?.textContent || 'Workspace') + ' | SkillMatch';
    } catch (error) {
        content.innerHTML = top('Could not load this page',error.message,link('Back to overview',workspace()));
    }
}
async function startWorkspace() {
    if (!sessionStorage.getItem(tokenKey)) {
        location.replace('/login');
        return;
    }
    try {
        user = await api('/auth/me');
        nav();
        $('#menu').onclick = () => {
            const expanded = $('#sidebar').classList.toggle('shown');
            $('#menu').setAttribute('aria-expanded',String(expanded));
        };
        $('#logout').onclick = async () => {
            try {
                await api('/auth/logout','POST');
                sessionStorage.removeItem(tokenKey);
                location.replace('/login');
            } catch (error) { toast(error.message); }
        };
        await render();
    } catch (error) { content.innerHTML = top('Could not load workspace',error.message,link('Sign in','/login')); }
}
if (content) startWorkspace();
else if ($('#account-content')) accountPage();

})();
