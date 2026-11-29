import { useAuth } from '../auth'
import { Card, Page } from '../components/ui'
import { useI18n } from '../i18n'

/** Privacy statement, generated from the instance settings. Ranges should review and complete it. */
export default function Privacy() {
  const { t, lang } = useI18n()
  const { info } = useAuth()
  const controller = info?.rangeName || (lang === 'fr' ? 'l\'administrateur de cette installation' : lang === 'en' ? 'the administrator of this installation' : 'de beheerder van deze installatie')
  const contact = info?.privacyContact || info?.rangeEmail
  const retention = info?.dataRetentionMonths ?? 60
  const range = !!info?.rangeMode

  return (
    <Page title={t('privacy.title')}>
      <Card>
        <div className="prose">
          {lang === 'fr' ? (
            <>
              <p><strong>Responsable du traitement :</strong> {controller}{info?.rangeAddress ? `, ${info.rangeAddress}` : ''}.{contact && <> Contact : <a href={`mailto:${contact}`}>{contact}</a>.</>}</p>
              <h2>Quelles données ?</h2>
              <ul>
                <li>Compte : nom, prénom, e-mail, mot de passe (stocké uniquement sous forme de hachage bcrypt).</li>
                <li>Profil : date et lieu de naissance, numéro de registre national, nationalité, profession, adresse, téléphone.</li>
                <li>Vos armes, autorisations, licences et demandes modèle 4.</li>
                {range && <li>Vos visites au stand (heure d'entrée et de sortie, pas de tir, licence présentée).</li>}
              </ul>
              <h2>Pourquoi ?</h2>
              <ul>
                <li>Pour gérer vos armes et autorisations et préparer vos demandes (exécution du service que vous demandez, art. 6.1.b RGPD).</li>
                {range && <li>Pour tenir le registre des visiteurs du stand, vérifier les licences et vous contacter (consentement, art. 6.1.a, et obligation légale du stand, art. 6.1.c).</li>}
              </ul>
              <h2>Qui voit quoi ?</h2>
              <ul>
                <li>Vous seul voyez vos armes, vos documents et votre numéro de registre national.</li>
                <li>Les administrateurs voient votre nom, e-mail et rôle pour gérer les comptes.</li>
                {range && <li>Si vous l'acceptez, le personnel du stand voit votre nom, coordonnées, adresse, date de naissance, vos licences de tir et vos visites.</li>}
                <li>Aucune donnée n'est vendue ni transmise à des tiers. Arsenal n'utilise ni publicité ni traceurs.</li>
              </ul>
              <h2>Sécurité et conservation</h2>
              <p>Le numéro de registre national, les numéros de série et les demandes sont chiffrés (AES-256-GCM). Vos données sont conservées jusqu'à la suppression de votre compte.{range && ` Les visites sont supprimées automatiquement après ${retention} mois.`}</p>
              <h2>Vos droits</h2>
              <p>Via « Mes données », vous pouvez consulter et corriger vos données, les télécharger (portabilité), retirer votre consentement et supprimer votre compte. Vous pouvez aussi porter plainte auprès de l'Autorité de protection des données (autoriteprotectiondonnees.be).</p>
            </>
          ) : lang === 'en' ? (
            <>
              <p><strong>Controller:</strong> {controller}{info?.rangeAddress ? `, ${info.rangeAddress}` : ''}.{contact && <> Contact: <a href={`mailto:${contact}`}>{contact}</a>.</>}</p>
              <h2>Which data?</h2>
              <ul>
                <li>Account: name, e-mail, password (stored only as a bcrypt hash).</li>
                <li>Profile: date and place of birth, national register number, nationality, occupation, address, phone.</li>
                <li>Your weapons, licences, permits and Model 4 requests.</li>
                {range && <li>Your visits to the range (check-in and check-out time, lane, licence shown).</li>}
              </ul>
              <h2>Why?</h2>
              <ul>
                <li>To manage your weapons and licences and prepare your requests (performing the service you ask for, art. 6.1.b GDPR).</li>
                {range && <li>To keep the range's visitor register, check licences and contact you (consent, art. 6.1.a, and the range's legal obligations, art. 6.1.c).</li>}
              </ul>
              <h2>Who sees what?</h2>
              <ul>
                <li>Only you can see your weapons, documents and national register number.</li>
                <li>Administrators see your name, e-mail and role to manage accounts.</li>
                {range && <li>If you agree, range staff see your name, contact details, address, date of birth, shooting licences and visits.</li>}
                <li>No data is sold or passed to third parties. Arsenal uses no advertising or trackers.</li>
              </ul>
              <h2>Security and retention</h2>
              <p>National register numbers, serial numbers and requests are encrypted (AES-256-GCM). Your data is kept until you delete your account.{range && ` Visits are deleted automatically after ${retention} months.`}</p>
              <h2>Your rights</h2>
              <p>Under "My details" you can view and correct your data, download it (portability), withdraw consent and delete your account. You can also lodge a complaint with the Belgian Data Protection Authority (dataprotectionauthority.be).</p>
            </>
          ) : (
            <>
              <p><strong>Verwerkingsverantwoordelijke:</strong> {controller}{info?.rangeAddress ? `, ${info.rangeAddress}` : ''}.{contact && <> Contact: <a href={`mailto:${contact}`}>{contact}</a>.</>}</p>
              <h2>Welke gegevens?</h2>
              <ul>
                <li>Account: naam, voornaam, e-mail, wachtwoord (enkel als bcrypt-hash bewaard).</li>
                <li>Profiel: geboortedatum en -plaats, rijksregisternummer, nationaliteit, beroep, adres, telefoon.</li>
                <li>Uw wapens, vergunningen, licenties en model 4-aanvragen.</li>
                {range && <li>Uw bezoeken aan de schietstand (tijd van in- en uitchecken, baan, getoonde licentie).</li>}
              </ul>
              <h2>Waarom?</h2>
              <ul>
                <li>Om uw wapens en vergunningen te beheren en uw aanvragen voor te bereiden (uitvoering van de dienst die u vraagt, art. 6.1.b AVG).</li>
                {range && <li>Om het bezoekersregister van de schietstand bij te houden, licenties te controleren en u te contacteren (toestemming, art. 6.1.a, en wettelijke verplichting van de schietstand, art. 6.1.c).</li>}
              </ul>
              <h2>Wie ziet wat?</h2>
              <ul>
                <li>Enkel u ziet uw wapens, documenten en rijksregisternummer.</li>
                <li>Beheerders zien uw naam, e-mail en rol om accounts te beheren.</li>
                {range && <li>Als u akkoord gaat, ziet het personeel van de schietstand uw naam, contactgegevens, adres, geboortedatum, schietlicenties en bezoeken.</li>}
                <li>Er worden geen gegevens verkocht of aan derden doorgegeven. Arsenal gebruikt geen reclame of trackers.</li>
              </ul>
              <h2>Beveiliging en bewaring</h2>
              <p>Rijksregisternummers, serienummers en aanvragen worden versleuteld bewaard (AES-256-GCM). Uw gegevens blijven bewaard tot u uw account verwijdert.{range && ` Bezoeken worden automatisch verwijderd na ${retention} maanden.`}</p>
              <h2>Uw rechten</h2>
              <p>Via "Mijn gegevens" kunt u uw gegevens inkijken en verbeteren, downloaden (overdraagbaarheid), uw toestemming intrekken en uw account verwijderen. U kunt ook klacht indienen bij de Gegevensbeschermingsautoriteit (gegevensbeschermingsautoriteit.be).</p>
            </>
          )}
        </div>
      </Card>
    </Page>
  )
}
